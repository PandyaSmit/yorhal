package io.github.pandyasmit.yorhal.karvo.domain

/**
 * Clean transport boundary so future modes (e.g., Website QR / WebRTC P2P)
 * can plug into Karvo without rewriting UI, session approval, or storage layers.
 */
interface KarvoTransport {
    val isRunning: Boolean
    val listeningPort: Int
    fun start(port: Int)
    fun stop()
}
