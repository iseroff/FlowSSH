package org.iseroff.flowssh

import org.iseroff.flowssh.domain.parser.MetricsParser
import org.junit.Assert.assertEquals
import org.junit.Test

class MetricsParserTest {

    @Test
    fun `parses standard Ubuntu metrics output`() {
        val raw = """
            ===LOAD===
            0.42 0.35 0.28 1/312 19482
            ===CORES===
            4
            ===MEM===
                          total        used        free      shared  buff/cache   available
            Mem:           7952        2410        1820         120        3722        5120
            Swap:          2048           0        2048
            ===DISK===
            Filesystem      Size  Used Avail Use% Mounted on
            /dev/sda1        50G   18G   30G  38% /
            ===UPTIME===
            up 3 days, 4 hours, 12 minutes
            ===HOST===
            prod-api-01
        """.trimIndent()

        val metrics = MetricsParser.parse(raw, collectedAtMillis = 123456L)

        assertEquals(0.42f, metrics.cpuLoad1m, 0.001f)
        assertEquals(0.35f, metrics.cpuLoad5m, 0.001f)
        assertEquals(0.28f, metrics.cpuLoad15m, 0.001f)
        assertEquals(4, metrics.cpuCores)
        assertEquals(2410L, metrics.ramUsedMb)
        assertEquals(7952L, metrics.ramTotalMb)
        assertEquals("18G", metrics.diskUsed)
        assertEquals("50G", metrics.diskTotal)
        assertEquals(0.38f, metrics.diskPercent, 0.001f)
        assertEquals("/", metrics.diskMountPoint)
        assertEquals("3 д. 4 ч. 12 мин.", metrics.uptimeText)
        assertEquals("prod-api-01", metrics.hostname)
        assertEquals(123456L, metrics.collectedAtMillis)
    }

    @Test
    fun `parses wrapped two-line df output`() {
        val raw = """
            ===LOAD===
            1.20 0.90 0.70 2/100 500
            ===CORES===
            2
            ===MEM===
            Mem:           4096        1024        2048           0        1024        3072
            ===DISK===
            Filesystem                     Size  Used Avail Use% Mounted on
            /dev/mapper/ubuntu--vg-lv--0   98G   64G   29G  69% /
            ===UPTIME===
            up 1 week, 2 days, 5 minutes
            ===HOST===
            db-node
        """.trimIndent()

        val wrappedRaw = raw.replace(
            "/dev/mapper/ubuntu--vg-lv--0   98G   64G   29G  69% /",
            "/dev/mapper/ubuntu--vg-lv--0\n                               98G   64G   29G  69% /"
        )

        val metrics = MetricsParser.parse(wrappedRaw)
        assertEquals("64G", metrics.diskUsed)
        assertEquals("98G", metrics.diskTotal)
        assertEquals(0.69f, metrics.diskPercent, 0.001f)
        assertEquals("1 нед. 2 д. 5 мин.", metrics.uptimeText)
    }

    @Test
    fun `handles busybox fallback uptime and empty input safely`() {
        val raw = """
            ===LOAD===
            0.05 0.02 0.01 1/40 123
            ===CORES===
            1
            ===MEM===
            Mem:            512         128         256           0         128         384
            ===DISK===
            Filesystem                Size      Used Available Use% Mounted on
            /dev/root                 7.5G      2.1G      5.0G  28% /
            ===UPTIME===
             19:45:01 up 12 days,  3:14,  1 user,  load average: 0.05, 0.02, 0.01
            ===HOST===
            alpine-edge
        """.trimIndent()

        val metrics = MetricsParser.parse(raw)
        assertEquals("12 days,  3:14", metrics.uptimeText)
        assertEquals("2.1G", metrics.diskUsed)
        assertEquals(0.28f, metrics.diskPercent, 0.001f)

        val empty = MetricsParser.parse("")
        assertEquals(0f, empty.cpuLoad1m, 0.001f)
        assertEquals(1, empty.cpuCores)
        assertEquals(0L, empty.ramTotalMb)
        assertEquals("—", empty.hostname)
    }
}
