package com.homecare.app.feature_scan_domain

import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.AiSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class FakeAiEngine(
    private val responses: MutableList<String>,
    var status: OnDeviceStatus = OnDeviceStatus.AVAILABLE,
) : AiEngine {
    val requests = mutableListOf<AiRequest>()

    override suspend fun onDeviceStatus() = status
    override fun downloadOnDeviceModel(): Flow<DownloadProgress> = emptyFlow()
    override suspend fun generate(request: AiRequest): AiResult<String> {
        requests += request
        return AiResult(responses.removeAt(0), AiSource.ON_DEVICE, 42)
    }
}
