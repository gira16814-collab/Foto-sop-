package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.PhotoItem
import com.example.data.model.PhotoSourceType
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// --- DUCKDUCKGO WEB IMAGE SEARCH DTOs (Keyless Google-Style Internet Image Index) ---
data class DuckDuckGoImageResponse(
    val results: List<DuckDuckGoImageDto> = emptyList(),
    val next: String? = null
)

data class DuckDuckGoImageDto(
    val title: String = "",
    val image: String = "",
    val thumbnail: String = "",
    val url: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val source: String = ""
)

// --- WALLHAVEN HD BACKGROUND / WALLPAPER DTOs ---
data class WallhavenSearchResponse(
    val data: List<WallhavenItemDto> = emptyList()
)

data class WallhavenItemDto(
    val id: String = "",
    val category: String = "",
    @Json(name = "dimension_x") val dimensionX: Int = 0,
    @Json(name = "dimension_y") val dimensionY: Int = 0,
    val path: String = "",
    val thumbs: WallhavenThumbsDto = WallhavenThumbsDto()
)

data class WallhavenThumbsDto(
    val large: String = "",
    val original: String = "",
    val small: String = ""
)

interface WallhavenApiService {
    @GET("api/v1/search")
    suspend fun searchWallpapers(
        @Query("q") query: String,
        @Query("purity") purity: String = "100",
        @Query("sorting") sorting: String = "relevance",
        @Query("page") page: Int = 1
    ): WallhavenSearchResponse
}

// --- ITUNES APP & GAME LOGO SEARCH DTOs (512x512 Crisp App/Game Icons) ---
data class ItunesSearchResponse(
    val results: List<ItunesAppDto> = emptyList()
)

data class ItunesAppDto(
    val trackId: Long = 0L,
    val trackName: String = "",
    val artistName: String = "",
    val artworkUrl512: String = "",
    val artworkUrl100: String = "",
    val primaryGenreName: String = ""
)

interface ItunesApiService {
    @GET("search")
    suspend fun searchAppIcons(
        @Query("term") term: String,
        @Query("entity") entity: String = "software",
        @Query("limit") limit: Int = 25
    ): ItunesSearchResponse
}

// --- UNSPLASH DTOs ---
data class UnsplashSearchResponse(
    val results: List<UnsplashPhotoDto> = emptyList()
)

data class UnsplashPhotoDto(
    val id: String = "",
    @Json(name = "alt_description") val altDescription: String? = null,
    val description: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val urls: UnsplashUrlsDto = UnsplashUrlsDto(),
    val user: UnsplashUserDto = UnsplashUserDto()
)

data class UnsplashUrlsDto(
    val raw: String = "",
    val full: String = "",
    val regular: String = "",
    val small: String = ""
)

data class UnsplashUserDto(
    val name: String = ""
)

interface UnsplashApiService {
    @GET("search/photos")
    suspend fun searchPhotos(
        @Header("Authorization") authHeader: String,
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20
    ): UnsplashSearchResponse

    @GET("photos")
    suspend fun getCuratedPhotos(
        @Header("Authorization") authHeader: String,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("order_by") orderBy: String = "popular"
    ): List<UnsplashPhotoDto>
}

// --- PIXABAY DTOs ---
data class PixabaySearchResponse(
    val hits: List<PixabayHitDto> = emptyList()
)

data class PixabayHitDto(
    val id: Long = 0L,
    val tags: String = "",
    @Json(name = "webformatURL") val webformatUrl: String = "",
    @Json(name = "largeImageURL") val largeImageUrl: String = "",
    @Json(name = "imageWidth") val imageWidth: Int = 0,
    @Json(name = "imageHeight") val imageHeight: Int = 0,
    val user: String = ""
)

interface PixabayApiService {
    @GET("api/")
    suspend fun searchPhotos(
        @Query("key") apiKey: String,
        @Query("q") query: String,
        @Query("image_type") imageType: String = "photo",
        @Query("safesearch") safeSearch: Boolean = true,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20
    ): PixabaySearchResponse
}

// --- WIKIMEDIA COMMONS DTOs (Keyless Authorized Public Photography & Logos) ---
data class WikimediaResponse(
    val query: WikimediaQueryDto? = null
)

data class WikimediaQueryDto(
    val pages: Map<String, WikimediaPageDto>? = null
)

data class WikimediaPageDto(
    val pageid: Long = 0L,
    val title: String = "",
    val imageinfo: List<WikimediaImageInfoDto>? = null
)

data class WikimediaImageInfoDto(
    val url: String = "",
    val thumburl: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val mime: String? = null,
    val extmetadata: Map<String, WikimediaMetaValueDto>? = null
)

data class WikimediaMetaValueDto(
    val value: String? = null
)

interface WikimediaApiService {
    @GET("w/api.php")
    suspend fun searchPhotos(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrnamespace") gsrNamespace: Int = 6,
        @Query("gsrsearch") query: String,
        @Query("gsrlimit") limit: Int = 20,
        @Query("gsroffset") offset: Int = 0,
        @Query("prop") prop: String = "imageinfo",
        @Query("iiprop") iiProp: String = "url|size|mime|extmetadata",
        @Query("iiurlwidth") thumbWidth: Int = 800,
        @Query("format") format: String = "json"
    ): WikimediaResponse
}

// --- OPENVERSE API DTOs (Keyless Creative Commons Photography) ---
data class OpenverseSearchResponse(
    val results: List<OpenverseImageDto> = emptyList()
)

data class OpenverseImageDto(
    val id: String = "",
    val title: String? = null,
    val url: String = "",
    val thumbnail: String? = null,
    val creator: String? = null,
    val license: String? = null,
    val source: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

interface OpenverseApiService {
    @GET("v1/images/")
    suspend fun searchPhotos(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("mature") mature: Boolean = false
    ): OpenverseSearchResponse
}

// --- PICSUM API DTOs (Curated Photography Feed) ---
data class PicsumPhotoDto(
    val id: String = "",
    val author: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @Json(name = "download_url") val downloadUrl: String = ""
)

interface PicsumApiService {
    @GET("v2/list")
    suspend fun getPhotos(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 24
    ): List<PicsumPhotoDto>
}

object PhotoApiClients {
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    internal val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val orig = chain.request()
                val reqBuilder = orig.newBuilder()
                if (orig.header("User-Agent") == null) {
                    reqBuilder.header("User-Agent", BROWSER_USER_AGENT)
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()
    }

    val wallhavenService: WallhavenApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://wallhaven.cc/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WallhavenApiService::class.java)
    }

    val itunesService: ItunesApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://itunes.apple.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ItunesApiService::class.java)
    }

    val unsplashService: UnsplashApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.unsplash.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UnsplashApiService::class.java)
    }

    val pixabayService: PixabayApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://pixabay.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PixabayApiService::class.java)
    }

    val wikimediaService: WikimediaApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://commons.wikimedia.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WikimediaApiService::class.java)
    }

    val openverseService: OpenverseApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.openverse.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenverseApiService::class.java)
    }

    val picsumService: PicsumApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://picsum.photos/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PicsumApiService::class.java)
    }
}

/**
 * Keyless Web Image Search client (DuckDuckGo i.js primary + Bing Images async fallback).
 * Enables Google-style internet-wide search for any keyword: app logos, game logos,
 * backgrounds, wallpapers, icons, people, vehicles, nature, and general web photos.
 */
object WebImageSearchClient {
    private const val TAG = "WebImageSearch"
    private val vqdCache = ConcurrentHashMap<String, String>()
    private val vqdRegex = Regex("""vqd=['"]([0-9a-zA-Z_-]+)['"]|vqd=([0-9-]+)""")
    private val bingMJsonRegex = Regex("""\bm="([^"]+)"""")
    private val ddgAdapter by lazy {
        PhotoApiClients.moshi.adapter(DuckDuckGoImageResponse::class.java)
    }

    fun searchWebImages(query: String, page: Int, categoryLabel: String): List<PhotoItem> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()

        val ddgResults = runCatching { searchDuckDuckGo(clean, page, categoryLabel) }
            .onFailure { Log.w(TAG, "DDG web search fallback: ${it.message}") }
            .getOrDefault(emptyList())

        if (ddgResults.isNotEmpty()) return ddgResults

        return runCatching { searchBingFallback(clean, page, categoryLabel) }
            .onFailure { Log.w(TAG, "Bing web search fallback: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun searchDuckDuckGo(query: String, page: Int, categoryLabel: String): List<PhotoItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        var vqd = vqdCache[query.lowercase()]
        if (vqd.isNullOrBlank()) {
            vqd = fetchDuckDuckGoVqd(encoded) ?: return emptyList()
            vqdCache[query.lowercase()] = vqd
        }

        val offset = ((page - 1).coerceAtLeast(0)) * 35
        val apiUrl = "https://duckduckgo.com/i.js?l=us-en&o=json&q=$encoded&vqd=$vqd&f=,,,,,&p=1&s=$offset"
        val req = Request.Builder()
            .url(apiUrl)
            .header("Referer", "https://duckduckgo.com/")
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        var jsonBody: String? = null
        PhotoApiClients.okHttpClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) {
                jsonBody = resp.body?.string()
            } else if (resp.code == 403 || resp.code == 418) {
                vqdCache.remove(query.lowercase())
            }
        }

        // Refresh VQD token once if expired
        if (jsonBody.isNullOrBlank()) {
            val freshVqd = fetchDuckDuckGoVqd(encoded) ?: return emptyList()
            vqdCache[query.lowercase()] = freshVqd
            val retryUrl = "https://duckduckgo.com/i.js?l=us-en&o=json&q=$encoded&vqd=$freshVqd&f=,,,,,&p=1&s=$offset"
            val retryReq = Request.Builder()
                .url(retryUrl)
                .header("Referer", "https://duckduckgo.com/")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .build()
            PhotoApiClients.okHttpClient.newCall(retryReq).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                jsonBody = resp.body?.string()
            }
        }

        val parsed = jsonBody?.let { ddgAdapter.fromJson(it) } ?: return emptyList()
        return parsed.results.mapNotNull { dto ->
            dto.toDomain(categoryLabel)
        }
    }

    private fun fetchDuckDuckGoVqd(encodedQuery: String): String? {
        val req = Request.Builder()
            .url("https://duckduckgo.com/?q=$encodedQuery&iax=images&ia=images")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        PhotoApiClients.okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val html = resp.body?.string().orEmpty()
            val match = vqdRegex.find(html) ?: return null
            return match.groupValues[1].ifBlank { match.groupValues[2] }.takeIf { it.isNotBlank() }
        }
    }

    private fun searchBingFallback(query: String, page: Int, categoryLabel: String): List<PhotoItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val first = ((page - 1).coerceAtLeast(0)) * 35 + 1
        val url = "https://www.bing.com/images/async?q=$encoded&first=$first&count=35&adlt=moderate"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        val html = PhotoApiClients.okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }

        val items = mutableListOf<PhotoItem>()
        bingMJsonRegex.findAll(html).forEachIndexed { index, match ->
            val unescaped = match.groupValues[1]
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
            val murl = Regex(""""murl"\s*:\s*"(https://[^"]+)"""").find(unescaped)?.groupValues?.get(1)
            val turl = Regex(""""turl"\s*:\s*"(https://[^"]+)"""").find(unescaped)?.groupValues?.get(1)
            val title = Regex(""""t"\s*:\s*"([^"]+)"""").find(unescaped)?.groupValues?.get(1)
            if (murl != null && !murl.endsWith(".svg", ignoreCase = true)) {
                val safeThumb = turl ?: murl
                val host = murl.substringAfter("://").substringBefore("/").removePrefix("www.")
                items.add(
                    PhotoItem(
                        id = "web_${(murl.hashCode().toUInt()).toString(16)}_$index",
                        title = title?.trim()?.take(80)?.ifBlank { "$categoryLabel Web Image" } ?: "$categoryLabel Web Image",
                        photoUrl = murl,
                        thumbnailUrl = safeThumb,
                        downloadUrl = murl,
                        category = categoryLabel,
                        sourceName = "Web · $host",
                        sourceType = PhotoSourceType.WEB_IMAGE,
                        licenseInfo = "Web Image Search — verify usage rights on $host"
                    )
                )
            }
        }
        return items
    }
}

private fun String.stripHtmlTags(): String =
    replace(Regex("<[^>]*>"), "").trim()

fun DuckDuckGoImageDto.toDomain(category: String): PhotoItem? {
    if (!image.startsWith("https://")) return null
    val lower = image.lowercase()
    if (lower.endsWith(".svg") || lower.contains("svg+xml")) return null
    val safeThumb = thumbnail.takeIf { it.startsWith("https://") } ?: image
    val domain = url.substringAfter("://", "").substringBefore("/").removePrefix("www.")
    val sourceLabel = if (domain.isNotBlank()) "Web · $domain" else "Web Image Search"
    return PhotoItem(
        id = "ddg_${image.hashCode().toUInt().toString(16)}",
        title = title.trim().take(80).ifBlank { "$category Photo" },
        photoUrl = image,
        thumbnailUrl = safeThumb,
        downloadUrl = image,
        category = category,
        sourceName = sourceLabel,
        sourceType = PhotoSourceType.WEB_IMAGE,
        licenseInfo = "Web Image Search${if (domain.isNotBlank()) " from $domain" else ""}",
        width = width,
        height = height
    )
}

fun WallhavenItemDto.toDomain(categoryLabel: String): PhotoItem? {
    if (!path.startsWith("https://")) return null
    val thumb = thumbs.large.ifBlank { thumbs.original }.ifBlank { thumbs.small }
    if (!thumb.startsWith("https://")) return null
    return PhotoItem(
        id = "wh_$id",
        title = "$categoryLabel HD Background ($dimensionX×$dimensionY)",
        photoUrl = path,
        thumbnailUrl = thumb,
        downloadUrl = path,
        category = categoryLabel,
        sourceName = "Wallhaven HD",
        sourceType = PhotoSourceType.WALLHAVEN,
        licenseInfo = "Wallhaven HD Wallpaper — Personal & Desktop/Mobile Background",
        width = dimensionX,
        height = dimensionY
    )
}

fun ItunesAppDto.toDomain(categoryLabel: String): PhotoItem? {
    val iconUrl = artworkUrl512.ifBlank { artworkUrl100 }
    if (!iconUrl.startsWith("https://")) return null
    val thumbUrl = artworkUrl100.takeIf { it.startsWith("https://") } ?: iconUrl
    return PhotoItem(
        id = "app_$trackId",
        title = "${trackName.trim().take(65)} Logo",
        photoUrl = iconUrl,
        thumbnailUrl = thumbUrl,
        downloadUrl = iconUrl,
        category = primaryGenreName.ifBlank { categoryLabel },
        sourceName = "App & Game Icons",
        sourceType = PhotoSourceType.APP_STORE_LOGO,
        photographerName = artistName,
        licenseInfo = "Official App Store Icon (512×512) — ${artistName.ifBlank { "Publisher" }}",
        width = 512,
        height = 512
    )
}

fun UnsplashPhotoDto.toDomain(category: String): PhotoItem = PhotoItem(
    id = "unsplash_$id",
    title = (altDescription ?: description ?: "Unsplash Photography").replaceFirstChar { it.uppercase() }.take(80),
    photoUrl = urls.regular.ifBlank { urls.full },
    thumbnailUrl = urls.small.ifBlank { urls.regular },
    downloadUrl = urls.full.ifBlank { urls.regular },
    category = category,
    sourceName = "Unsplash",
    sourceType = PhotoSourceType.UNSPLASH,
    photographerName = user.name,
    licenseInfo = "Unsplash License — Free to use with attribution",
    width = width,
    height = height
)

fun PixabayHitDto.toDomain(category: String): PhotoItem = PhotoItem(
    id = "pixabay_$id",
    title = tags.split(",").firstOrNull()?.trim()?.replaceFirstChar { it.uppercase() } ?: "Pixabay Photo",
    photoUrl = largeImageUrl.ifBlank { webformatUrl },
    thumbnailUrl = webformatUrl.ifBlank { largeImageUrl },
    downloadUrl = largeImageUrl.ifBlank { webformatUrl },
    category = category,
    sourceName = "Pixabay",
    sourceType = PhotoSourceType.PIXABAY,
    photographerName = user,
    licenseInfo = "Pixabay Content License — Free for personal use",
    width = imageWidth,
    height = imageHeight
)

fun WikimediaPageDto.toDomain(category: String): PhotoItem? {
    val info = imageinfo?.firstOrNull() ?: return null
    val mime = info.mime.orEmpty()
    if (!mime.startsWith("image/") || mime.contains("tiff") || mime.contains("djvu")) {
        return null
    }
    if (!info.url.startsWith("https://")) return null
    val thumb = info.thumburl?.takeIf { it.startsWith("https://") }
    // For SVG logos, use Wikimedia's rasterized 800px PNG thumburl for both preview & download
    val isSvg = mime.contains("svg", ignoreCase = true) || info.url.endsWith(".svg", ignoreCase = true)
    if (isSvg && thumb == null) return null
    val effectivePreview = thumb ?: info.url
    val effectiveDownload = if (isSvg) thumb!! else info.url

    val cleanTitle = title
        .removePrefix("File:")
        .substringBeforeLast(".")
        .replace("_", " ")
        .trim()
        .take(80)
        .ifBlank { "Wikimedia Photography" }
    val artist = info.extmetadata?.get("Artist")?.value?.stripHtmlTags()?.take(60).orEmpty()
    val license = info.extmetadata?.get("LicenseShortName")?.value?.stripHtmlTags() ?: "Wikimedia Commons License"
    return PhotoItem(
        id = "wiki_$pageid",
        title = cleanTitle,
        photoUrl = effectivePreview,
        thumbnailUrl = effectivePreview,
        downloadUrl = effectiveDownload,
        category = category,
        sourceName = "Wikimedia Commons",
        sourceType = PhotoSourceType.WIKIMEDIA,
        photographerName = artist,
        licenseInfo = "$license — Authorized public media",
        width = info.width,
        height = info.height
    )
}

fun OpenverseImageDto.toDomain(category: String): PhotoItem? {
    if (!url.startsWith("https://")) return null
    val thumb = thumbnail?.takeIf { it.startsWith("https://") } ?: url
    val isSvgUrl = url.endsWith(".svg", ignoreCase = true)
    if (isSvgUrl && thumbnail.isNullOrBlank()) return null
    return PhotoItem(
        id = "ov_${id.take(36)}",
        title = title?.trim()?.take(80)?.ifBlank { "Creative Commons Photo" } ?: "Creative Commons Photo",
        photoUrl = if (isSvgUrl) thumb else url,
        thumbnailUrl = thumb,
        downloadUrl = if (isSvgUrl) thumb else url,
        category = category,
        sourceName = source?.replaceFirstChar { it.uppercase() } ?: "Openverse CC",
        sourceType = PhotoSourceType.OPENVERSE,
        photographerName = creator.orEmpty(),
        licenseInfo = "Creative Commons ${license?.uppercase() ?: "CC"} — Authorized open license",
        width = width ?: 0,
        height = height ?: 0
    )
}

fun PicsumPhotoDto.toDomain(category: String, trending: Boolean = false, popular: Boolean = false, featured: Boolean = false): PhotoItem =
    PhotoItem(
        id = "picsum_$id",
        title = "Editorial Frame by $author",
        photoUrl = "https://picsum.photos/id/$id/1200/900",
        thumbnailUrl = "https://picsum.photos/id/$id/600/450",
        downloadUrl = downloadUrl.ifBlank { "https://picsum.photos/id/$id/1920/1440" },
        category = category,
        sourceName = "Editorial Curated",
        sourceType = PhotoSourceType.PICSUM,
        photographerName = author,
        licenseInfo = "Unsplash / Picsum Open Photography",
        isTrending = trending,
        isPopular = popular,
        isFeatured = featured,
        width = width,
        height = height
    )
