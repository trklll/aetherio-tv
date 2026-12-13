package com.nuvio.tv.data.remote.api

import com.nuvio.tv.data.remote.dto.ProviderHubAddonDirectoryDto
import com.nuvio.tv.domain.model.PluginManifest
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

interface ProviderHubApi {
    @GET("addons.json")
    suspend fun getAddonDirectory(): Response<ProviderHubAddonDirectoryDto>

    @GET("manifest.json")
    suspend fun getScriptManifest(): Response<PluginManifest>

    @Streaming
    @GET
    suspend fun getScriptCode(@Url url: String): Response<ResponseBody>
}
