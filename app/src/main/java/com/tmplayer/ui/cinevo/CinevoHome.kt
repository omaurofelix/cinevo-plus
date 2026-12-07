package com.tmplayer.ui.cinevo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tmplayer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/*
 * The catalog home, over TMDB while the Telegram side is not wired in: the carousel, the shelves
 * and the floating bar of the design, with real posters so the look can be judged on a phone.
 * Everything here is throwaway scaffolding around the layout; the data comes from TMDB's trending
 * list and each card's ambient colour is taken from its own poster.
 */

private const val IMAGE_ROOT = "https://image.tmdb.org/t/p/"
private const val API_BASE = "https://api.themoviedb.org/3"

/** The carousel card's side margins: the card is a little narrower than the page. */
private val HERO_SIDE = 34.dp

/** What the ground falls back to when a poster cannot be read. */
private val FALLBACK_GROUND = Color(0xFF16242B)

/** One title on the screen. [path] is TMDB's poster path; [color] is sampled from the poster. */
internal data class CinevoItem(
    val id: Int,
    val title: String,
    val path: String,
    val year: String?,
    val kind: String,
    val score: String?,
    val color: Color = FALLBACK_GROUND,
)

/** The poster at the size the carousel draws, or at a card's size. */
private fun posterUrl(path: String, wide: Boolean): String =
    IMAGE_ROOT + (if (wide) "w780" else "w342") + path

/** A tiny poster loader: no image library in this module, so a downscaled decode and two maps. */
private object CinevoPosters {
    private val images = ConcurrentHashMap<String, ImageBitmap?>()
    private val colors = ConcurrentHashMap<String, Color>()

    private fun decode(url: String, sampleSize: Int): android.graphics.Bitmap? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.inputStream.use { stream ->
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
            android.graphics.BitmapFactory.decodeStream(stream, null, options)
        }
    }.getOrNull()

    /** The poster at a size worth drawing. */
    suspend fun image(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (images.containsKey(url)) return@withContext images[url]
        val bitmap = decode(url, 2)
        val image = bitmap?.asImageBitmap()
        images[url] = image
        image
    }

    /**
     * The poster's own average colour, from a coarse grid of its pixels: a cheap way to a ground
     * that belongs to the art, instead of a blur of it. Very dark posters are lifted a little,
     * since their colour would otherwise vanish into the page.
     */
    suspend fun color(url: String): Color = withContext(Dispatchers.IO) {
        colors[url] ?: run {
            val bitmap = decode(url, 10)
            val sampled = bitmap?.let { averageOf(it) } ?: FALLBACK_GROUND
            bitmap?.recycle()
            colors[url] = sampled
            sampled
        }
    }

    private fun averageOf(bitmap: android.graphics.Bitmap): Color {
        var red = 0
        var green = 0
        var blue = 0
        var count = 0
        val stepX = (bitmap.width / 8).coerceAtLeast(1)
        val stepY = (bitmap.height / 8).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                red += android.graphics.Color.red(pixel)
                green += android.graphics.Color.green(pixel)
                blue += android.graphics.Color.blue(pixel)
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return FALLBACK_GROUND
        var r = red / count
        var g = green / count
        var b = blue / count
        val top = maxOf(r, g, b)
        if (top in 1..69) {
            val lift = 70f / top
            r = (r * lift).toInt().coerceAtMost(255)
            g = (g * lift).toInt().coerceAtMost(255)
            b = (b * lift).toInt().coerceAtMost(255)
        }
        return Color(android.graphics.Color.rgb(r, g, b))
    }
}

/** Trending titles, in Portuguese, with the poster only where TMDB has one. */
private suspend fun fetchTrending(): List<CinevoItem> = withContext(Dispatchers.IO) {
    runCatching {
        val key = BuildConfig.TMDB_API_KEY
        if (key.isBlank()) return@runCatching emptyList<CinevoItem>()
        val connection = URL("$API_BASE/trending/all/week?api_key=$key&language=pt-BR&page=1")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val results = JSONObject(body).getJSONArray("results")
        val out = ArrayList<CinevoItem>()
        for (index in 0 until results.length()) {
            val item = results.getJSONObject(index)
            val poster = item.optString("poster_path").takeIf { it.isNotEmpty() && it != "null" } ?: continue
            val title = item.optString("title").ifEmpty { item.optString("name") }
            if (title.isEmpty()) continue
            val date = item.optString("release_date").ifEmpty { item.optString("first_air_date") }
            out += CinevoItem(
                id = item.optInt("id"),
                title = title,
                path = poster,
                year = date.take(4).takeIf { it.length == 4 },
                kind = if (item.optString("media_type") == "tv") "Série" else "Filme",
                score = item.optDouble("vote_average", 0.0)
                    .takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.1f", it) },
            )
        }
        out
    }.getOrDefault(emptyList())
}

@Composable
internal fun CinevoHome() {
    var items by remember { mutableStateOf(emptyList<CinevoItem>()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val fetched = fetchTrending()
        items = fetched
        loading = false
        // The carousel's ground belongs to each poster: the first few are sampled once, up front.
        val sampled = fetched.take(6).associate { item -> item.id to CinevoPosters.color(posterUrl(item.path, true)) }
        if (sampled.isNotEmpty()) items = fetched.map { item -> sampled[item.id]?.let { item.copy(color = it) } ?: item }
    }
    val hero = items.take(5)
    val pager = rememberPagerState(pageCount = { hero.size.coerceAtLeast(1) })
    val current = hero.getOrNull(pager.currentPage)
    val ambient by animateColorAsState(current?.color ?: FALLBACK_GROUND, tween(500), label = "ambient")
    var tab by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0D0F))) {
        // The ground under the carousel: the current poster's own colour, fading into the page.
        Box(
            Modifier
                .fillMaxWidth()
                .height(620.dp)
                .background(
                    Brush.verticalGradient(
                        0f to ambient,
                        0.2f to ambient.copy(alpha = 0.85f),
                        0.45f to ambient.copy(alpha = 0.5f),
                        0.7f to ambient.copy(alpha = 0.2f),
                        1f to Color.Transparent,
                    ),
                ),
        )

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 108.dp)) {
            // The logo's band, then the air under it, before any art.
            Spacer(Modifier.statusBarsPadding().height(46.dp))
            Spacer(Modifier.height(28.dp))
            if (loading) {
                Box(Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) {
                    Text("Carregando o catálogo…", color = Color(0xFFA9B1B8), fontSize = 13.sp)
                }
            } else if (hero.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) {
                    Text("Nada do TMDB ainda. Confira a chave.", color = Color(0xFFA9B1B8), fontSize = 13.sp)
                }
            } else {
                // Shorter than the poster's own shape, as the reference's card is: the art keeps its
                // title band and the line under it sits on the card's own scrim.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cardWidth = maxWidth - HERO_SIDE * 2
                    HorizontalPager(
                        state = pager,
                        contentPadding = PaddingValues(horizontal = HERO_SIDE),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth().height(cardWidth * 1.33f),
                    ) { page ->
                        val item = hero[page]
                        HeroCard(
                            item = item,
                            url = posterUrl(item.path, true),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    repeat(hero.size) { dot ->
                        Box(
                            Modifier
                                .padding(horizontal = 3.dp)
                                .height(5.dp)
                                .width(if (dot == pager.currentPage) 18.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (dot == pager.currentPage) Color(0xFFF2F4F5) else Color(0xFF464D54)),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Shelf("Em alta", items.drop(5).take(12))
            Shelf("Adicionados recentemente", items.drop(17).take(12))
            Spacer(Modifier.height(8.dp))
        }

        // The header, fixed, with its own black fall-off over the art.
        Box(
            Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.92f), 0.5f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent),
                ),
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp, start = 22.dp, end = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "cinevo",
                color = Color(0xFFF7F8F9),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.1).sp,
            )
            Text(
                "+",
                color = Color(0xFF2CA9E1),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.1).sp,
            )
            Spacer(Modifier.weight(1f))
            SearchGlyph()
        }

        GlassBar(current = tab, onSelect = { tab = it }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** The card in the carousel: the poster, its scrim, and the line of type and year on that scrim. */
@Composable
private fun HeroCard(item: CinevoItem, url: String, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, url) { value = CinevoPosters.image(url) }
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(item.color)) {
        image?.let {
            Image(it, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.52f to Color.Transparent,
                        0.8f to Color.Black.copy(alpha = 0.5f),
                        1f to Color.Black.copy(alpha = 0.82f),
                    ),
                ),
        )
        Text(
            listOfNotNull(item.kind, item.year, item.score?.let { "IMDb $it" }).joinToString(" · "),
            color = Color(0xFFE4E7E9),
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = 15.dp),
        )
    }
}

@Composable
private fun Shelf(title: String, items: List<CinevoItem>) {
    if (items.isEmpty()) return
    Spacer(Modifier.height(17.dp))
    Row(
        Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, bottom = 9.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, color = Color(0xFFF2F4F5), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text("Ver todos", color = Color(0xFF8B939A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        items.take(3).forEach { item ->
            Column(Modifier.width(96.dp)) {
                PosterImage(
                    item = item,
                    url = posterUrl(item.path, false),
                    modifier = Modifier.fillMaxWidth().height(144.dp).clip(RoundedCornerShape(9.dp)),
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    item.title,
                    color = Color(0xFFF2F4F5),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(item.year, item.kind).joinToString(" · "),
                    color = Color(0xFF8B939A),
                    fontSize = 10.sp,
                )
            }
        }
    }
}

/** The poster of a shelf card, with the light fall-off at its foot. */
@Composable
private fun PosterImage(item: CinevoItem, url: String, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, url) { value = CinevoPosters.image(url) }
    Box(modifier.background(item.color)) {
        image?.let {
            Image(it, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.68f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f))),
        )
    }
}

/** The magnifier: a ring and its handle, drawn rather than assembled from boxes. */
@Composable
private fun SearchGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 2.2.dp.toPx()
        val tint = Color(0xFFF7F8F9)
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.33f,
            center = Offset(size.width * 0.42f, size.height * 0.42f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.66f, size.height * 0.66f),
            end = Offset(size.width * 0.93f, size.height * 0.93f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** The bar's four glyphs, by position: house, compass, bookmark, person. */
@Composable
private fun BarGlyph(kind: Int, tint: Color, filled: Boolean) {
    Canvas(Modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            0 -> {
                val house = Path().apply {
                    moveTo(w * 0.5f, h * 0.13f)
                    lineTo(w * 0.9f, h * 0.45f)
                    lineTo(w * 0.9f, h * 0.88f)
                    lineTo(w * 0.1f, h * 0.88f)
                    lineTo(w * 0.1f, h * 0.45f)
                    close()
                }
                if (filled) drawPath(house, tint) else drawPath(house, tint, style = stroke)
            }
            1 -> {
                drawCircle(tint, radius = w * 0.4f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                val needle = Path().apply {
                    moveTo(w * 0.65f, h * 0.35f)
                    lineTo(w * 0.43f, h * 0.53f)
                    lineTo(w * 0.35f, h * 0.65f)
                    lineTo(w * 0.57f, h * 0.47f)
                    close()
                }
                drawPath(needle, tint)
            }
            2 -> {
                val mark = Path().apply {
                    moveTo(w * 0.27f, h * 0.13f)
                    lineTo(w * 0.73f, h * 0.13f)
                    lineTo(w * 0.73f, h * 0.87f)
                    lineTo(w * 0.5f, h * 0.65f)
                    lineTo(w * 0.27f, h * 0.87f)
                    close()
                }
                if (filled) drawPath(mark, tint) else drawPath(mark, tint, style = stroke)
            }
            else -> {
                drawCircle(tint, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.31f), style = stroke)
                val shoulders = Path().apply {
                    moveTo(w * 0.14f, h * 0.87f)
                    cubicTo(w * 0.14f, h * 0.6f, w * 0.86f, h * 0.6f, w * 0.86f, h * 0.87f)
                }
                drawPath(shoulders, tint, style = stroke)
            }
        }
    }
}

/** The floating bar: a narrow frosted slab at the foot, the name only on the chosen tab. */
@Composable
private fun GlassBar(current: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf("Início", "Explorar", "Minha lista", "Perfil")
    val shape = RoundedCornerShape(19.dp)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp, start = 26.dp, end = 26.dp)
            .fillMaxWidth()
            .height(53.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE62C333A), Color(0xE61C2228), Color(0xE6161B20)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val chosen = index == current
            Row(
                Modifier
                    .height(39.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (chosen) Color(0xFF40474E) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = if (chosen) 14.dp else 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarGlyph(kind = index, tint = if (chosen) Color(0xFFFBFCFC) else Color(0xFFD2D7DA), filled = chosen)
                if (chosen) {
                    Spacer(Modifier.width(7.dp))
                    Text(label, color = Color(0xFFFBFCFC), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
