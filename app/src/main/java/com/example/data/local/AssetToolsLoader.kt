package com.example.data.local

import android.content.Context
import com.example.model.AiToolDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetToolsLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val moshi: Moshi
) {
    suspend fun loadBundledTools(): List<AiToolDto> = withContext(Dispatchers.IO) {
        val rawJson = context.assets.open("ai_tools.json")
            .bufferedReader()
            .use { it.readText() }
        val listType = Types.newParameterizedType(List::class.java, AiToolDto::class.java)
        val adapter = moshi.adapter<List<AiToolDto>>(listType)
        adapter.fromJson(rawJson).orEmpty()
    }
}
