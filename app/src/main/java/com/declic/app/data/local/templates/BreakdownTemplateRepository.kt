package com.declic.app.data.local.templates

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BreakdownTemplateStep(
    val title: String,
    val estimatedMinutes: Int,
)

@Serializable
data class BreakdownTemplate(
    val id: String,
    val title: String,
    val category: String,
    val keywords: List<String>,
    val steps: List<BreakdownTemplateStep>,
)

interface BreakdownTemplateRepository {
    fun getAllTemplates(): List<BreakdownTemplate>
}

class LocalBreakdownTemplateRepository(
    private val jsonProvider: () -> String,
) : BreakdownTemplateRepository {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val cachedTemplates: List<BreakdownTemplate> by lazy {
        runCatching {
            json.decodeFromString<List<BreakdownTemplate>>(jsonProvider())
        }.getOrDefault(emptyList())
    }

    override fun getAllTemplates(): List<BreakdownTemplate> = cachedTemplates

    companion object {
        const val ASSET_FILE_NAME = "breakdown_templates.json"

        fun fromAssets(context: Context): LocalBreakdownTemplateRepository {
            val appContext = context.applicationContext
            return LocalBreakdownTemplateRepository {
                appContext.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
            }
        }
    }
}
