package com.tmplayer.ui.cinevo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import java.util.concurrent.ConcurrentHashMap

/*
 * The catalog home, over TMDB while the Telegram side is not wired in: the carousel, the shelves
 * and the floating bar of the design, with real posters so the look can be judged on a phone.
 * Everything here is throwaway scaffolding around the layout; the data comes from TMDB's trending
 * list and each card's ambient colour is taken from its own poster.
 */

private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
private const val API_BASE = "https://api.themoviedb.org/3"

/** One title on the screen. [poster] is a full URL; [color] is sampled from the poster itself. */
internal data class CinevoItem(
    val id: Int,
    val title: String,
    val poster: String,
    val year: String?,
    val kind: String,
    val score: String?,
    val color: Color = Color(0xFF1B2A31),
)

/** A tiny poster loader: no image library in this module, so a downscaled decode and a map. */
private object CinevoPosters {
    private val cache = ConcurrentHashMap<String, ImageBitmap?>()

    suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache[url]?.let { return@withContext it }
        val bitmap = runCatching {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.inputStream.use { stream ->
                val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                android.graphics.BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()
        val image = bitmap?.asImageBitmap()
        cache[url] = image
        image
    }

    /** The poster's average colour, from a coarse grid of its own pixels. */
    fun averageColor(image: ImageBitmap): Color {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        val stepX = (image.width / 8).coerceAtLeast(1)
        val stepY = (image.height / 8).coerceAtLeast(1)
        var y = 0
        while (y < image.height) {
            var x = 0
            while (x < image.width) {
                val pixel = image.toPixel(x, y)
                r += pixel.red * 255
                g += pixel.green * 255
                b += pixel.blue * 255
                n++
                x += stepX
            }
            y += stepY
        }
        if (n == 0) return Color(0xFF1B2A31)
        return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    private fun ImageBitmap.toPixel(x: Int, y: Int): Color {
        val pixels = IntArray(1)
        readPixels(pixels, 0, 1, x, y, 1, 1)
        return Color(pixels[0])
    }
}

/** Trending titles, in Portuguese, with the poster only where TMDB has one. */
private suspend fun fetchTrending(): List<CinevoItem> = withContext(Dispatchers.IO) {
    runCatching {
        val key = BuildConfig.TMDB_API_KEY
        if (key.isBlank()) return@runCatching emptyList()
        val connection = URL("$API_BASE/trending/all/week?api_key=$key&language=pt-BR&page=1")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val results = JSONObject(body).getJSONArray("results")
        buildList {
            for (index in 0 until results.length()) {
                val item = results.getJSONObject(index)
                val poster = item.optString("poster_path").takeIf { it.isNotEmpty() && it != "null" } ?: continue
                val title = item.optString("title").ifEmpty { item.optString("name") }
                if (title.isEmpty()) continue
                val date = item.optString("release_date").ifEmpty { item.optString("first_air_date") }
                add(
                    CinevoItem(
                        id = item.optInt("id"),
                        title = title,
                        poster = IMAGE_BASE + poster,
                        year = date.take(4).takeIf { it.length == 4 },
                        kind = if (item.optString("media_type") == "tv") "Série" else "Filme",
                        score = item.optDouble("vote_average", 0.0)
                            .takeIf { it > 0.0 }?.let { String.format(java.util.Locale.US, "%.1f", it) },
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

@Composable
internal fun CinevoHome() {
    var items by remember { mutableStateOfList() }
    var loading by remember { androidx.compose.runtime.mutableStateOf(true) }
    LaunchedEffect(Unit) {
        items = fetchTrending()
        loading = false
    }
    val hero = items.take(5)
    val pager = rememberPagerState(pageCount = { hero.size.coerceAtLeast(1) })
    val current = hero.getOrNull(pager.currentPage)
    val ambient by animateColorAsState(current?.color ?: Color(0xFF16242B), tween(500), label = "ambient")
    var tab by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0D0F))) {
        // The ground under the carousel: the current poster's own colour, fading into the page.
        Box(
            Modifier
                .fillMaxWidth()
                .height(460.dp)
                .background(
                    Brush.verticalGradient(
                        0f to ambient,
                        0.16f to ambient.copy(alpha = 0.82f),
                        0.38f to ambient.copy(alpha = 0.46f),
                        0.62f to ambient.copy(alpha = 0.18f),
                        1f to Color.Transparent,
                    ),
                ),
        )

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 104.dp)) {
            Spacer(Modifier.statusBarsPadding().height(44.dp))
            if (loading) {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    Text("Carregando o catálogo…", color = Color(0xFFA9B1B8), fontSize = 13.sp)
                }
            } else if (hero.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    Text("Nada do TMDB ainda. Confira a chave.", color = Color(0xFFA9B1B8), fontSize = 13.sp)
                }
            } else {
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 42.dp),
                    pageSpacing = 8.dp,
                    modifier = Modifier.fillMaxWidth().height(306.dp),
                ) { page ->
                    val item = hero[page]
                    PosterImage(
                        item = item,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                Spacer(Modifier.height(11.dp))
                Text(
                    current?.title.orEmpty(),
                    color = Color(0xFFF2F4F5),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Text(
                    listOfNotNull(current?.kind, current?.year, current?.score?.let { "IMDb $it" }).joinToString(" · "),
                    color = Color(0xFFA9B1B8),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    repeat(hero.size) { dot ->
                        Box(
                            Modifier
                                .padding(horizontal = 2.5.dp)
                                .height(5.dp)
                                .width(if (dot == pager.currentPage) 14.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (dot == pager.currentPage) Color(0xFF2CA9E1) else Color(0xFF333A40)),
                        )
                    }
                }
            }

            Shelf("Em alta", items.drop(5).take(12))
            Shelf("Adicionados recentemente", items.drop(17).take(12))
            Spacer(Modifier.height(8.dp))
        }

        // The header, fixed, with its own black fall-off over the art.
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.9f), 0.55f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent),
                ),
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("cinevo", color = Color(0xFFF2F4F5), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
            Text("+", color = Color(0xFF2CA9E1), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            SearchGlyph()
        }

        GlassBar(current = tab, onSelect = { tab = it }, modifier = Modifier.align(Alignment.BottomCenter))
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
                    modifier = Modifier.fillMaxWidth().height(142.dp).clip(RoundedCornerShape(9.dp)),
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

/** The poster itself, with the light fall-off at its foot so a title over it stays readable. */
@Composable
private fun PosterImage(item: CinevoItem, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, item.poster) { value = CinevoPosters.load(item.poster) }
    Box(modifier.background(item.color)) {
        image?.let {
            Image(it, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))),
        )
    }
}

@Composable
private fun SearchGlyph() {
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(13.dp).border(1.6.dp, Color(0xFFF2F4F5), CircleShape))
        Box(
            Modifier
                .padding(start = 13.dp, top = 13.dp)
                .size(6.dp)
                .background(Color(0xFFF2F4F5), CircleShape)
                .width(1.6.dp)
                .height(6.dp),
        )
    }
}

/** The floating bar: frosted, with the name only on the chosen tab. */
@Composable
private fun GlassBar(current: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf("Início", "Explorar", "Minha lista", "Perfil")
    Row(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .height(58.dp)
            .clip(CircleShape)
            .background(Color(0xFF1A1F23).copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val chosen = index == current
            Row(
                Modifier
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(if (chosen) Color.White.copy(alpha = 0.13f) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = if (chosen) 16.dp else 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .background(if (chosen) Color(0xFFF2F4F5) else Color(0xFFAEB6BC), RoundedCornerShape(4.dp)),
                )
                if (chosen) {
                    Spacer(Modifier.width(7.dp))
                    Text(label, color = Color(0xFFF2F4F5), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun mutableStateOfList() = androidx.compose.runtime.mutableStateOf<List<CinevoItem>>(emptyList())
