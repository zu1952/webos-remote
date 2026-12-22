package com.remotecontrol.tv.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.TimeUnit

data class NetworkDiagnosticsReport(
    val wifiConnected: Boolean,
    val vpnActive: Boolean,
    val localIpv4: String?,
    val targetIp: String?,
    val port3001Open: Boolean?,
    val port3000Open: Boolean?,
    val latencyMs: Long?
)

object NetworkDiagnostics {

    suspend fun run(context: Context, targetIp: String?): NetworkDiagnosticsReport =
        withContext(Dispatchers.IO) {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

            val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            val localIp = findLocalIpv4(context)
            val cleanTarget = targetIp?.trim()?.takeIf { it.isNotEmpty() }

            var port3001: Boolean? = null
            var port3000: Boolean? = null
            var latencyMs: Long? = null

            if (cleanTarget != null) {
                val r3001 = probeTcpPort(cleanTarget, 3001)
                val r3000 = probeTcpPort(cleanTarget, 3000)
                port3001 = r3001 != null
                port3000 = r3000 != null
                latencyMs = listOfNotNull(r3001, r3000).minOrNull()
            }

            NetworkDiagnosticsReport(
                wifiConnected = wifiConnected,
                vpnActive = vpnActive,
                localIpv4 = localIp,
                targetIp = cleanTarget,
                port3001Open = port3001,
                port3000Open = port3000,
                latencyMs = latencyMs
            )
        }

    private fun probeTcpPort(ip: String, port: Int, timeoutMs: Int = 1200): Long? {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        }.getOrNull()
    }

    private val excludedInterfacePrefixes = listOf(
        "tun", "tap", "ppp", "wg", "rmnet", "ccmni", "pdp", "wwan", "dummy", "v4-rmnet", "ipsec", "lo"
    )
    private val preferredInterfacePrefixes = listOf(
        "wlan", "eth", "en", "wifi", "ap", "swlan"
    )

    internal fun selectPreferredLanIpv4(candidates: List<Pair<String, String>>): String? {
        val valid = candidates.filter { (ifaceName, ip) ->
            val lowerIface = ifaceName.trim().lowercase()
            val excluded = excludedInterfacePrefixes.any { lowerIface.startsWith(it) }
            !excluded && LocalTlsClient.isPrivateLanIp(ip) && !ip.startsWith("127.")
        }
        val preferred = valid.firstOrNull { (ifaceName, _) ->
            val lowerIface = ifaceName.trim().lowercase()
            preferredInterfacePrefixes.any { lowerIface.startsWith(it) }
        }
        return (preferred ?: valid.firstOrNull())?.second
    }

    @Suppress("DEPRECATION")
    private fun findLanIpFromConnectivityManager(context: Context): String? {
        return runCatching {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            val networks = buildList<Network> {
                cm.activeNetwork?.let { add(it) }
                cm.allNetworks.forEach { net -> if (net !in this) add(net) }
            }
            for (network in networks) {
                val caps = cm.getNetworkCapabilities(network) ?: continue
                val isLan = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                if (!isLan || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                val linkProps = cm.getLinkProperties(network) ?: continue
                for (linkAddr in linkProps.linkAddresses) {
                    val addr = linkAddr.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (LocalTlsClient.isPrivateLanIp(host) && !host.startsWith("127.")) {
                            return@runCatching host
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun findLocalIpv4(context: Context? = null): String? {
        if (context != null) {
            findLanIpFromConnectivityManager(context)?.let { return it }
        }
        return runCatching {
            val pairs = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .mapNotNull { addr -> addr.hostAddress?.let { iface.name to it } }
                }
            selectPreferredLanIpv4(pairs)
        }.getOrNull()
    }

    private val cityClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val outdatedCityReplacements = mapOf(
        // Kazakhstan
        "алма-ата" to "Алматы",
        "alma-ata" to "Almaty",
        "нур-султан" to "Астана",
        "целиноград" to "Астана",
        "акмола" to "Астана",
        "nur-sultan" to "Astana",
        "tselinograd" to "Astana",
        "akmola" to "Astana",
        "чимкент" to "Шымкент",
        "chimkent" to "Shymkent",
        "семипалатинск" to "Семей",
        "semipalatinsk" to "Semey",
        "актюбинск" to "Актобе",
        "aktyubinsk" to "Aktobe",
        "кустанай" to "Костанай",
        "kustanay" to "Kostanay",
        "джамбул" to "Тараз",
        "жамбыл" to "Тараз",
        "dzhambul" to "Taraz",
        "zhambyl" to "Taraz",
        "гурьев" to "Атырау",
        "guryev" to "Atyrau",
        "шевченко" to "Актау",
        "shevchenko" to "Aktau",
        "кзыл-орда" to "Кызылорда",
        "kzyl-orda" to "Kyzylorda",
        "талды-курган" to "Талдыкорган",
        "taldy-kurgan" to "Taldykorgan",
        "кокчетав" to "Кокшетау",
        "kokchetav" to "Kokshetau",
        "джезказган" to "Жезказган",
        "dzhezkazgan" to "Zhezkazgan",
        "капчагай" to "Конаев",
        "капшагай" to "Конаев",
        "kapchagay" to "Konaev",
        "kapshagay" to "Konaev",
        "новый узень" to "Жанаозен",
        "зыряновск" to "Алтай",
        "ермак" to "Аксу",
        // Kyrgyzstan
        "фрунзе" to "Бишкек",
        "frunze" to "Bishkek",
        "пржевальск" to "Каракол",
        "przhevalsk" to "Karakol",
        "рыбачье" to "Балыкчы",
        // Tajikistan
        "ленинабад" to "Худжанд",
        "leninabad" to "Khujand",
        "курган-тюбе" to "Бохтар",
        "kurgan-tyube" to "Bokhtar",
        "qurghonteppa" to "Bokhtar",
        "ура-тюбе" to "Истаравшан",
        "ura-tyube" to "Istaravshan",
        "чкаловск" to "Бустон",
        "кайраккум" to "Гулистон",
        "орджоникидзеабад" to "Вахдат",
        // Turkmenistan
        "красноводск" to "Туркменбаши",
        "krasnovodsk" to "Turkmenbashi",
        "чарджоу" to "Туркменабат",
        "чарджев" to "Туркменабат",
        "chardzhou" to "Turkmenabat",
        "ташауз" to "Дашогуз",
        "tashauz" to "Dashoguz",
        "небит-даг" to "Балканабат",
        "nebit-dag" to "Balkanabat",
        // Caucasus & CIS
        "кировабад" to "Гянджа",
        "али-байрамлы" to "Ширван",
        "ленинакан" to "Гюмри",
        "кировакан" to "Ванадзор",
        "ленинград" to "Санкт-Петербург",
        "свердловск" to "Екатеринбург",
        "куйбышев" to "Самара",
        "горький" to "Нижний Новгород",
        "калинин" to "Тверь",
        "днепропетровск" to "Днепр",
        "кировоград" to "Кропивницкий"
    )

    private val englishToCyrillicCityReplacements = mapOf(
        "almaty" to "Алматы",
        "astana" to "Астана",
        "shymkent" to "Шымкент",
        "karaganda" to "Караганда",
        "aktobe" to "Актобе",
        "taraz" to "Тараз",
        "pavlodar" to "Павлодар",
        "ust-kamenogorsk" to "Усть-Каменогорск",
        "oskemen" to "Усть-Каменогорск",
        "semey" to "Семей",
        "atyrau" to "Атырау",
        "kostanay" to "Костанай",
        "kyzylorda" to "Кызылорда",
        "uralsk" to "Уральск",
        "petropavl" to "Петропавловск",
        "petropavlovsk" to "Петропавловск",
        "aktau" to "Актау",
        "temirtau" to "Темиртау",
        "turkestan" to "Туркестан",
        "kokshetau" to "Кокшетау",
        "taldykorgan" to "Талдыкорган",
        "ekibastuz" to "Экибастуз",
        "konaev" to "Конаев",
        "zhezkazgan" to "Жезказган",
        "bishkek" to "Бишкек",
        "osh" to "Ош",
        "karakol" to "Каракол",
        "tashkent" to "Ташкент",
        "samarkand" to "Самарканд",
        "bukhara" to "Бухара",
        "dushanbe" to "Душанбе",
        "khujand" to "Худжанд",
        "ashgabat" to "Ашхабад",
        "baku" to "Баку",
        "yerevan" to "Ереван",
        "tbilisi" to "Тбилиси",
        "moscow" to "Москва"
    )

    internal fun normalizeCityName(raw: String, languageTag: String = "ru"): String {
        val clean = raw.trim()
        val normalized = outdatedCityReplacements[clean.lowercase()] ?: clean
        if (!languageTag.lowercase().startsWith("en")) {
            return englishToCyrillicCityReplacements[normalized.lowercase()] ?: normalized
        }
        return normalized
    }

    internal fun parseDetectedCityJson(raw: String, languageTag: String = "ru"): String? {
        return runCatching {
            val obj = JSONObject(raw)
            if (obj.has("success") && !obj.optBoolean("success", true)) return@runCatching null
            val city = obj.optString("city", "").trim()
            city.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                ?.let { normalizeCityName(it, languageTag) }
        }.getOrNull()
    }

    suspend fun detectCity(languageTag: String): String? = withContext(Dispatchers.IO) {
        val lang = if (languageTag.lowercase().startsWith("en")) "en" else "ru"
        runCatching {
            val req = Request.Builder()
                .url("https://ipwho.is/?lang=$lang")
                .get()
                .build()
            cityClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                parseDetectedCityJson(body, languageTag)
            }
        }.getOrNull()
    }

    fun formatSummary(
        report: NetworkDiagnosticsReport,
        tvConnectionType: String? = null,
        tvOnInternet: Boolean? = null,
        isTvConnected: Boolean = false
    ): String {
        val parts = mutableListOf<String>()
        parts += if (report.wifiConnected) {
            AppLocaleManager.tr(
                ru = "Wi-Fi: Подключён",
                en = "Wi-Fi: Connected",
                fr = "Wi-Fi : Connecté",
                es = "Wi-Fi: Conectado",
                de = "WLAN: Verbunden",
                ar = "Wi-Fi: متصل",
                zhHant = "Wi-Fi：已連線",
                ko = "Wi-Fi: 연결됨",
                ja = "Wi-Fi：接続済み"
            )
        } else {
            AppLocaleManager.tr(
                ru = "Wi-Fi: Нет",
                en = "Wi-Fi: Off",
                fr = "Wi-Fi : Désactivé",
                es = "Wi-Fi: Desactivado",
                de = "WLAN: Aus",
                ar = "Wi-Fi: متوقف",
                zhHant = "Wi-Fi：未連線",
                ko = "Wi-Fi: 꺼짐",
                ja = "Wi-Fi：オフ"
            )
        }
        parts += if (report.vpnActive) {
            AppLocaleManager.tr(
                ru = "VPN: Вкл",
                en = "VPN: On",
                fr = "VPN : Activé",
                es = "VPN: Activada",
                de = "VPN: An",
                ar = "VPN: مفعّل",
                zhHant = "VPN：開啟",
                ko = "VPN: 켜짐",
                ja = "VPN：オン"
            )
        } else {
            AppLocaleManager.tr(
                ru = "VPN: Выкл",
                en = "VPN: Off",
                fr = "VPN : Désactivé",
                es = "VPN: Desactivada",
                de = "VPN: Aus",
                ar = "VPN: متوقف",
                zhHant = "VPN：關閉",
                ko = "VPN: 꺼짐",
                ja = "VPN：オフ"
            )
        }
        if (report.targetIp != null || isTvConnected) {
            val tvReachable = isTvConnected || report.port3001Open == true || report.port3000Open == true
            parts += if (tvReachable) {
                AppLocaleManager.tr(
                    ru = "Связь с ТВ: ОК",
                    en = "TV connection: OK",
                    fr = "Connexion TV : OK",
                    es = "Conexión TV: OK",
                    de = "TV-Verbindung: OK",
                    ar = "الاتصال بالتلفاز: ممتاز",
                    zhHant = "電視連線：正常",
                    ko = "TV 연결: 정상",
                    ja = "テレビ接続：OK"
                )
            } else {
                AppLocaleManager.tr(
                    ru = "Связь с ТВ: Нет связи",
                    en = "TV connection: Unreachable",
                    fr = "Connexion TV : Inaccessible",
                    es = "Conexión TV: Sin respuesta",
                    de = "TV-Verbindung: Nicht erreichbar",
                    ar = "الاتصال بالتلفاز: غير متاح",
                    zhHant = "電視連線：無法連線",
                    ko = "TV 연결: 응답 없음",
                    ja = "テレビ接続：応答なし"
                )
            }
        }
        if (tvConnectionType != null || tvOnInternet != null) {
            val connLabel = when (tvConnectionType) {
                "wifi" -> "Wi-Fi"
                "wired" -> AppLocaleManager.tr(
                    ru = "Кабель",
                    en = "Ethernet",
                    fr = "Ethernet",
                    es = "Cable",
                    de = "LAN",
                    ar = "كابل",
                    zhHant = "有線網路",
                    ko = "유선",
                    ja = "有線"
                )
                else -> null
            }
            val internetLabel = when (tvOnInternet) {
                true -> AppLocaleManager.tr(
                    ru = "интернет ОК",
                    en = "Internet OK",
                    fr = "Internet OK",
                    es = "Internet OK",
                    de = "Internet OK",
                    ar = "الإنترنت يعمل",
                    zhHant = "網際網路正常",
                    ko = "인터넷 정상",
                    ja = "ネット接続OK"
                )
                false -> AppLocaleManager.tr(
                    ru = "нет интернета",
                    en = "no Internet",
                    fr = "pas d'Internet",
                    es = "sin Internet",
                    de = "kein Internet",
                    ar = "لا يوجد إنترنت",
                    zhHant = "無網際網路",
                    ko = "인터넷 없음",
                    ja = "ネット未接続"
                )
                null -> null
            }
            val tvNetValue = when {
                connLabel != null && internetLabel != null -> "$connLabel ($internetLabel)"
                connLabel != null -> connLabel
                internetLabel != null -> internetLabel
                else -> null
            }
            if (tvNetValue != null) {
                parts += AppLocaleManager.tr(
                    ru = "ТВ: $tvNetValue",
                    en = "TV: $tvNetValue",
                    fr = "TV : $tvNetValue",
                    es = "TV: $tvNetValue",
                    de = "TV: $tvNetValue",
                    ar = "التلفاز: $tvNetValue",
                    zhHant = "電視：$tvNetValue",
                    ko = "TV: $tvNetValue",
                    ja = "テレビ：$tvNetValue"
                )
            }
        }
        return parts.joinToString(" | ")
    }
}
