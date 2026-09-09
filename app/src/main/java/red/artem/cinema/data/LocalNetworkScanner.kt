package red.artem.cinema.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * Локальный автоскан: сам находит cinema-сервер в сети, без ввода IP.
 *
 * Как работает:
 * 1. Берёт локальный IPv4 телефона (wifi), считает подсеть /24.
 * 2. Параллельно (до 48 потоков) пробует TCP-коннект к каждому адресу на порт 5000.
 * 3. Кто ответил — подтверждает через лёгкий GET /api/ips (только наш сервер отдаёт JSON-массив).
 * 4. Возвращает список найденных адресов.
 */
object LocalNetworkScanner {

    /** Локальный IPv4 текущего устройства (wlan0/en0). */
    fun localIpv4(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var result: String? = null
            for (ni in Collections.list(interfaces)) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses) {
                    val ip = addr.hostAddress ?: continue
                    if (addr is Inet4Address && !ip.startsWith("127.")) {
                        result = ip
                        break
                    }
                }
                if (result != null) break
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Сканирует подсеть /24 и находит серверы, отвечающие на probePath.
     * @param onProgress колбэк прогресса (проверено, всего).
     * @return список адресов вида "http://ip:port".
     */
    suspend fun scan(
        port: Int = 5000,
        probePath: String = "/api/ips",
        connectTimeoutMs: Int = 250,
        probeTimeoutMs: Int = 1500,
        onProgress: (checked: Int, total: Int) -> Unit = { _, _ -> },
    ): List<String> = withContext(Dispatchers.IO) {
        val local = localIpv4()
        if (local == null) return@withContext emptyList()
        val parts = local.split(".")
        if (parts.size != 4) return@withContext emptyList()
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}."
        val total = 254

        val semaphore = Semaphore(48)
        val found = ConcurrentLinkedQueue<String>()
        val checked = AtomicInteger(0)

        coroutineScope {
            (1..254).map { i ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val host = "$prefix$i"
                        if (tryConnect(host, port, connectTimeoutMs) &&
                            probe(host, port, probePath, probeTimeoutMs)
                        ) {
                            found.add("http://$host:$port")
                        }
                        val c = checked.incrementAndGet()
                        onProgress(c, total)
                    }
                }
            }.awaitAll()
        }
        found.sorted()
    }

    private fun tryConnect(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun probe(host: String, port: Int, path: String, timeoutMs: Int): Boolean {
        return try {
            val conn = URL("http://$host:$port$path").openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.requestMethod = "GET"
            val code = conn.responseCode
            val body = try {
                conn.inputStream?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
            conn.disconnect()
            code == 200 && body.trimStart().startsWith("[")
        } catch (_: Exception) {
            false
        }
    }
}