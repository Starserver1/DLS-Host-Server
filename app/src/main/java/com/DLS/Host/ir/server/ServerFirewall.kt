package com.DLS.Host.ir.server

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Real IP Firewall (blocklist) and sliding-window per-IP Rate Limiter.
 */
object ServerFirewall {
    private val requestTimestamps = ConcurrentHashMap<String, MutableList<Long>>()
    private val blockedHitsCounter = AtomicLong(0L)
    private val rateLimitedHitsCounter = AtomicLong(0L)

    private val _blockedHits = MutableStateFlow(0L)
    val blockedHits: StateFlow<Long> = _blockedHits.asStateFlow()

    private val _rateLimitedHits = MutableStateFlow(0L)
    val rateLimitedHits: StateFlow<Long> = _rateLimitedHits.asStateFlow()

    enum class Verdict { ALLOW, IP_BLOCKED, RATE_LIMITED }

    fun check(
        clientIp: String,
        blockedIpsCsv: String,
        rateLimitEnabled: Boolean,
        maxRequestsPerMinute: Int
    ): Verdict {
        val ip = clientIp.trim()
        // Never lock out localhost from itself unless explicitly entered as full exact match
        val blockedSet = blockedIpsCsv.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        if (blockedSet.contains(ip)) {
            _blockedHits.value = blockedHitsCounter.incrementAndGet()
            return Verdict.IP_BLOCKED
        }

        if (!rateLimitEnabled || maxRequestsPerMinute <= 0) {
            return Verdict.ALLOW
        }

        val now = System.currentTimeMillis()
        val windowStart = now - 60_000L
        val bucket = requestTimestamps.getOrPut(ip) { mutableListOf() }
        synchronized(bucket) {
            bucket.removeAll { it < windowStart }
            if (bucket.size >= maxRequestsPerMinute) {
                _rateLimitedHits.value = rateLimitedHitsCounter.incrementAndGet()
                return Verdict.RATE_LIMITED
            }
            bucket.add(now)
        }
        return Verdict.ALLOW
    }

    fun resetStats() {
        blockedHitsCounter.set(0L)
        rateLimitedHitsCounter.set(0L)
        _blockedHits.value = 0L
        _rateLimitedHits.value = 0L
        requestTimestamps.clear()
    }
}
