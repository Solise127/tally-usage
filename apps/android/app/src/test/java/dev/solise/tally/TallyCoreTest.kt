package dev.solise.tally

import dev.solise.tally.data.ModelPricingRates
import dev.solise.tally.data.PricingEngine
import dev.solise.tally.data.PricingTable
import dev.solise.tally.data.QueueBucket
import dev.solise.tally.data.TimeRange
import dev.solise.tally.data.UsageAggregator
import dev.solise.tally.data.WebDavClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class TallyCoreTest {
    private val samplePricing = PricingEngine(
        PricingTable(
            exact = mapOf(
                "anthropic/claude-sonnet-4" to ModelPricingRates(
                    input = 3.0,
                    output = 15.0,
                    cacheRead = 0.3,
                    cacheWrite = 3.75,
                ),
                "openai/gpt-5" to ModelPricingRates(
                    input = 1.25,
                    output = 10.0,
                    cacheRead = 0.125,
                ),
            ),
        ),
    )

    @Test
    fun pricingEngineMatchesPrefixSuffixAndReportedCost() {
        val claudeRow = QueueBucket(
            hourStart = "2026-12-26T02:00:00Z",
            source = "claude",
            model = "claude-sonnet-4-high",
            project = "tally",
            inputTokens = 1_000_000,
            outputTokens = 100_000,
            cachedInputTokens = 1_000_000,
            cacheCreationInputTokens = 0,
            reasoningOutputTokens = 100_000,
        )
        // 1M * $3 + 0.1M * $15 + 1M * $0.3 + 0.1M * $15 = 3 + 1.5 + 0.3 + 1.5 = $6.30
        assertEquals(6.30, samplePricing.computeRowCost(claudeRow), 1e-6)

        val cursorRow = claudeRow.copy(source = "cursor", reportedCostUsd = 1.23)
        assertEquals(1.23, samplePricing.computeRowCost(cursorRow), 1e-6)
    }

    @Test
    fun webDavParserHandlesNamespacesAndUrls() {
        val url = WebDavClient.buildUrl(
            "https://dav.jianguoyun.com/dav/",
            "/tally-usage/../tally-usage/",
            listOf("devices", "dev-1"),
            trailingSlash = true,
        )
        assertEquals("https://dav.jianguoyun.com/dav/tally-usage/tally-usage/devices/dev-1/", url)

        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/tally-usage/devices/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/tally-usage/devices/dev-a/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>https://dav.jianguoyun.com/dav/tally-usage/devices/dev-b</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val entries = WebDavClient.parsePropfindXml(xml, "https://dav.jianguoyun.com/dav/tally-usage/devices/")
        assertEquals(listOf("dev-a", "dev-b"), entries.map { it.name })
        assertTrue(entries.all { it.isCollection })
    }

    @Test
    fun aggregatorSumsAcrossDevicesAndDedupesWithinDevice() {
        val now = Instant.parse("2026-12-26T10:00:00Z")
        val sharedKeyBucket = QueueBucket(
            hourStart = "2026-12-26T02:00:00Z",
            source = "claude",
            model = "claude-sonnet-4",
            project = "tally",
            inputTokens = 500,
            outputTokens = 500,
            totalTokens = 1000,
        )
        val deviceBuckets = mapOf(
            // Within dev-a: second line overwrites first line (last-wins)
            "dev-a" to listOf(
                sharedKeyBucket.copy(inputTokens = 100, outputTokens = 100, totalTokens = 200),
                sharedKeyBucket.copy(inputTokens = 600, outputTokens = 400, totalTokens = 1000),
            ),
            // dev-b works in same half-hour: summed with dev-a (1000 + 500 = 1500)
            "dev-b" to listOf(
                sharedKeyBucket.copy(inputTokens = 300, outputTokens = 200, totalTokens = 500),
                QueueBucket(
                    hourStart = "2026-12-25T02:00:00Z",
                    source = "codex",
                    model = "gpt-5",
                    project = "other",
                    inputTokens = 200,
                    outputTokens = 100,
                    totalTokens = 300,
                ),
            ),
        )

        val allSnap = UsageAggregator.aggregate(
            deviceBuckets = deviceBuckets,
            selectedDeviceId = null,
            range = TimeRange.DAYS_7,
            pricing = samplePricing,
            zone = ZoneOffset.UTC,
            now = now,
        )
        assertEquals(1800L, allSnap.totalTokens)
        assertEquals(2, allSnap.bySource.size)
        assertEquals(1500L, allSnap.bySource.first { it.key == "claude" }.tokens)

        val onlyASnap = UsageAggregator.aggregate(
            deviceBuckets = deviceBuckets,
            selectedDeviceId = "dev-a",
            range = TimeRange.TODAY,
            pricing = samplePricing,
            zone = ZoneOffset.UTC,
            now = now,
        )
        assertEquals(1000L, onlyASnap.totalTokens)
        assertEquals(52 * 7, allSnap.heatmapPoints.size)
        assertEquals(2, allSnap.projectItems.size)
        assertEquals("tally", allSnap.projectItems.first().project)
        assertEquals(1, allSnap.projectItems.first().bySource.size)

        val multiFilterSnap = UsageAggregator.aggregate(
            deviceBuckets = deviceBuckets,
            selectedDeviceId = null,
            range = TimeRange.DAYS_7,
            pricing = samplePricing,
            selectedSources = setOf("codex"),
            zone = ZoneOffset.UTC,
            now = now,
        )
        assertEquals(300L, multiFilterSnap.totalTokens)
        assertEquals(2, samplePricing.catalogItems().size)
    }
}
