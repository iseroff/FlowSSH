package org.iseroff.flowssh.domain.model

data class ServerMetrics(
    val cpuLoad1m: Float,
    val cpuLoad5m: Float,
    val cpuLoad15m: Float,
    val cpuCores: Int,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val diskUsed: String,
    val diskTotal: String,
    val diskPercent: Float,
    val diskMountPoint: String,
    val uptimeText: String,
    val hostname: String,
    val collectedAtMillis: Long
) {
    val ramPercent: Float
        get() = if (ramTotalMb > 0L) {
            (ramUsedMb.toFloat() / ramTotalMb.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val cpuLoadRatio: Float
        get() = (cpuLoad1m / cpuCores.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}
