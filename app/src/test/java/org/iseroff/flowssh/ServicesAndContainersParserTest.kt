package org.iseroff.flowssh

import org.iseroff.flowssh.domain.model.ContainerEngine
import org.iseroff.flowssh.domain.model.ContainersStatus
import org.iseroff.flowssh.domain.model.ServicesStatus
import org.iseroff.flowssh.domain.parser.MetricsParser
import org.iseroff.flowssh.domain.parser.ServicesAndContainersParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicesAndContainersParserTest {

    @Test
    fun `parses docker ps output and sorts running containers first`() {
        val raw = """
            __ENGINE__:docker
            a1b2c3d4e5f6|redis-cache|redis:7-alpine|exited|Exited (0) 2 hours ago
            f6e5d4c3b2a1|nginx-proxy|nginx:1.27|running|Up 3 hours
            112233445566|api-worker|ghcr.io/app/api:latest|running|Up 2 days (healthy)
        """.trimIndent()

        val status = ServicesAndContainersParser.parseContainers(raw)
        assertTrue(status is ContainersStatus.Available)
        val available = status as ContainersStatus.Available

        assertEquals(ContainerEngine.DOCKER, available.engine)
        assertEquals(3, available.containers.size)
        assertEquals(2, available.runningCount)
        assertEquals("api-worker", available.containers[0].name)
        assertEquals("nginx-proxy", available.containers[1].name)
        assertEquals("redis-cache", available.containers[2].name)
        assertEquals("Up 3 hours", available.containers[1].status)
    }

    @Test
    fun `parses podman engine, empty list, unavailable marker, and permission error`() {
        val podmanRaw = """
            __ENGINE__:podman
            998877665544|caddy|docker.io/library/caddy:2|running|Up 12 minutes
        """.trimIndent()
        val podmanStatus = ServicesAndContainersParser.parseContainers(podmanRaw) as ContainersStatus.Available
        assertEquals(ContainerEngine.PODMAN, podmanStatus.engine)
        assertEquals(1, podmanStatus.containers.size)

        val emptyStatus = ServicesAndContainersParser.parseContainers("__ENGINE__:docker\n") as ContainersStatus.Available
        assertTrue(emptyStatus.containers.isEmpty())

        val unavailable = ServicesAndContainersParser.parseContainers(
            ServicesAndContainersParser.NO_CONTAINER_ENGINE_MARKER
        )
        assertTrue(unavailable is ContainersStatus.Unavailable)

        val permissionErr = ServicesAndContainersParser.parseContainers(
            "__ENGINE__:docker\npermission denied while trying to connect to the Docker daemon socket"
        )
        assertTrue(permissionErr is ContainersStatus.Error)
    }

    @Test
    fun `parses systemctl list-units, strips suffix and bullets, and sorts failed then running`() {
        val raw = """
            ● broken-job.service               loaded failed failed  Custom background job
              ssh.service                      loaded active running OpenBSD Secure Shell server
              cron.service                     loaded active running Regular background program processing daemon
              docker-cleanup.service           loaded inactive dead  Docker cleanup task
              network-online.service           loaded active exited  Wait for Network to be Configured
            ● broken-job.service               loaded failed failed  Custom background job
        """.trimIndent()

        val status = ServicesAndContainersParser.parseSystemdServices(raw)
        assertTrue(status is ServicesStatus.Available)
        val available = status as ServicesStatus.Available

        assertEquals(5, available.services.size)
        assertEquals(3, available.activeCount)
        assertEquals(1, available.failedCount)

        // Failed must be first, then running (alphabetically), then active/exited, then inactive/dead
        assertEquals("broken-job", available.services[0].unitName)
        assertTrue(available.services[0].isFailed)
        assertEquals("Custom background job", available.services[0].description)

        assertEquals("cron", available.services[1].unitName)
        assertEquals("ssh", available.services[2].unitName)
        assertEquals("network-online", available.services[3].unitName)
        assertEquals("docker-cleanup", available.services[4].unitName)
    }

    @Test
    fun `handles missing systemd marker and empty systemctl output`() {
        val unavailable = ServicesAndContainersParser.parseSystemdServices(
            ServicesAndContainersParser.NO_SYSTEMD_MARKER
        )
        assertTrue(unavailable is ServicesStatus.Unavailable)

        val empty = ServicesAndContainersParser.parseSystemdServices("   \n  ")
        assertTrue(empty is ServicesStatus.Available)
        assertTrue((empty as ServicesStatus.Available).services.isEmpty())
    }

    @Test
    fun `parses combined dashboard snapshot output without breaking MetricsParser`() {
        val combinedRaw = """
            ===LOAD===
            0.25 0.20 0.15 1/120 4321
            ===CORES===
            2
            ===MEM===
            Mem:           2048         512        1024           0         512        1536
            ===DISK===
            Filesystem      Size  Used Avail Use% Mounted on
            /dev/vda1        40G   10G   28G  26% /
            ===UPTIME===
            up 2 hours, 15 minutes
            ===HOST===
            vps-edge-01
            ===CONTAINERS===
            __ENGINE__:docker
            abc123|caddy|caddy:2|running|Up 2 hours
            ===SYSTEMD===
            nginx.service loaded active running A high performance web server
        """.trimIndent()

        val metrics = MetricsParser.parse(combinedRaw)
        assertEquals("vps-edge-01", metrics.hostname)
        assertEquals(512L, metrics.ramUsedMb)

        val (containers, services) = ServicesAndContainersParser.parseDashboardSections(combinedRaw)
        assertTrue(containers is ContainersStatus.Available)
        assertEquals(1, (containers as ContainersStatus.Available).containers.size)
        assertTrue(services is ServicesStatus.Available)
        assertEquals(1, (services as ServicesStatus.Available).services.size)
        assertEquals("nginx", services.services.first().unitName)
    }
}
