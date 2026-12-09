package com.example.ai

import com.example.model.VideoResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object VideoSearchService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private data class SeedVideo(val videoId: String, val tags: List<String>)

    // Curated real educational YouTube video IDs; every returned entry is verified live via YouTube oEmbed.
    private val verifiedCatalog = listOf(
        SeedVideo("pTnEG_WG32c", listOf("math", "algebra", "equation", "calculus", "geometry", "numbers", "addition")),
        SeedVideo("WUvTyaaNkzM", listOf("calculus", "derivative", "integral", "mathematics", "university")),
        SeedVideo("fNk_zzaMoSs", listOf("linear algebra", "vectors", "matrices", "mathematics")),
        SeedVideo("uixA8ZXx0KU", listOf("photosynthesis", "biology", "plant", "science", "cell", "respiration")),
        SeedVideo("URUJD5NEXC8", listOf("biology", "cell", "anatomy", "organelles", "science")),
        SeedVideo("bHIhgxav9LY", listOf("physics", "electricity", "circuit", "energy", "science")),
        SeedVideo("kKKM8Y-u7ds", listOf("physics", "newton", "motion", "force", "mechanics")),
        SeedVideo("FSyAehMdpyI", listOf("chemistry", "atom", "periodic", "molecules", "reactions")),
        SeedVideo("Yocja_N5s1I", listOf("history", "world", "civilization", "humanities")),
        SeedVideo("aircAruvnKk", listOf("neural", "computer", "ai", "programming", "technology", "skills")),
        SeedVideo("PkZNo7MFNFg", listOf("javascript", "coding", "programming", "digital", "computer")),
        SeedVideo("663w_gB9Q24", listOf("essay", "writing", "english", "grammar", "research", "literature"))
    )

    suspend fun searchVerifiedEducationalVideos(topic: String): List<VideoResource> =
        withContext(Dispatchers.IO) {
            val tokens = topic.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
            val ranked = verifiedCatalog.sortedByDescending { seed ->
                tokens.count { tok -> seed.tags.any { tag -> tag.contains(tok) || tok.contains(tag) } }
            }.take(4)

            val verifiedList = mutableListOf<VideoResource>()
            for (seed in ranked) {
                val watchUrl = "https://www.youtube.com/watch?v=${seed.videoId}"
                val oembedUrl = "https://www.youtube.com/oembed?url=${URLEncoder.encode(watchUrl, "UTF-8")}&format=json"
                try {
                    val req = Request.Builder().url(oembedUrl).build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            if (body.isNotBlank()) {
                                val json = JSONObject(body)
                                val title = json.optString("title", "").trim()
                                val author = json.optString("author_name", "Educational Channel").trim()
                                if (title.isNotEmpty()) {
                                    verifiedList.add(
                                        VideoResource(
                                            videoId = seed.videoId,
                                            title = title,
                                            author = author,
                                            watchUrl = watchUrl,
                                            embedUrl = "https://www.youtube.com/embed/${seed.videoId}",
                                            source = "YouTube (Verified via oEmbed)",
                                            verified = true
                                        )
                                    )
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Never emit unverified video records on network failure
                }
            }
            verifiedList
        }

    fun buildYouTubeTopicSearchUrl(topic: String, educationLevel: String): String {
        val encoded = URLEncoder.encode("$topic $educationLevel educational explanation", "UTF-8")
        return "https://www.youtube.com/results?search_query=$encoded"
    }
}
