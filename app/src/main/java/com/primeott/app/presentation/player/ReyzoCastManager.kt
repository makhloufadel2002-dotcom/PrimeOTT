package com.primeott.app.presentation.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AppFontManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * محرك البث الذكي للتلفاز (Reyzo TV Cast):
 * - يكتشف أجهزة التلفاز الذكية على نفس شبكة Wi-Fi عبر DLNA/UPnP (Samsung, LG, Sony, Android TV, Kodi, VLC)
 * - يرسل البث مباشرة إلى التلفاز عبر بروتوكول AVTransport SOAP مع أزرار تحكم (تشغيل/إيقاف مؤقت/إيقاف)
 * - يدعم أيضاً البث عبر Wireless Display / Smart View أو تطبيقات البث الخارجية (Web Video Caster / BubbleUPnP)
 * - يعمل للأفلام والمسلسلات وقنوات البث المباشر (Live TV)
 */
object ReyzoCastManager {

    private const val TAG = "ReyzoCastManager"

    data class CastDevice(
        val id: String,
        val name: String,
        val manufacturer: String,
        val controlUrl: String,
        val host: String
    )

    data class CastMediaRequest(
        val title: String,
        val streamUrl: String,
        val isLive: Boolean = false,
        val headers: Map<String, String> = emptyMap(),
        val subtitleLabel: String = ""
    )

    private val castHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    var connectedDevice: CastDevice? = null
        private set

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String =
        when (SessionManager.getLanguage(ctx)) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }

    fun showCastBottomSheet(
        context: Context,
        media: CastMediaRequest
    ) {
        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val fontBold = AppFontManager.getBold(context)
        val fontReg = AppFontManager.getRegular(context)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        var scanJob: Job? = null

        val dialog = BottomSheetDialog(context)
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }
        dialog.setOnDismissListener { scanJob?.cancel() }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(24))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0D1018"))
                cornerRadii = floatArrayOf(
                    dp(24).toFloat(), dp(24).toFloat(),
                    dp(24).toFloat(), dp(24).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }

        // Top handle
        root.addView(View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#38FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        })

        // Header row
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        headerRow.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_ui_cast)
            setColorFilter(Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                marginEnd = dp(10)
            }
        })
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = tr(context, "البث إلى التلفاز", "Diffuser sur la TV", "Cast to TV")
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = fontBold
        })
        titleCol.addView(TextView(context).apply {
            text = media.title.ifBlank { tr(context, "المحتوى الحالي", "Contenu actuel", "Current Media") }
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        headerRow.addView(titleCol)

        val btnRescan = TextView(context).apply {
            text = tr(context, "تحديث", "Actualiser", "Rescan")
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
        }
        headerRow.addView(btnRescan)
        root.addView(headerRow)

        val isOfflineLocal = media.streamUrl.startsWith("file://") ||
            media.streamUrl.startsWith("content://") ||
            media.streamUrl.startsWith("/")

        // Active TV remote control card (if currently casting to DLNA TV)
        val remoteControlsBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#1DE50914"))
                setStroke(dp(1), Color.parseColor("#66E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val tvRemoteStatus = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        remoteControlsBox.addView(tvRemoteStatus)

        val remoteBtnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun makeRemoteBtn(label: String, bgHex: String, onClick: () -> Unit): TextView = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onClick() }
        }
        remoteBtnRow.addView(makeRemoteBtn(tr(context, "تشغيل", "Lire", "Play"), "#26FFFFFF") {
            connectedDevice?.let { dev ->
                scope.launch(Dispatchers.IO) { sendAvTransportSimpleAction(dev, "Play") }
            }
        })
        remoteBtnRow.addView(makeRemoteBtn(tr(context, "إيقاف مؤقت", "Pause", "Pause"), "#26FFFFFF") {
            connectedDevice?.let { dev ->
                scope.launch(Dispatchers.IO) { sendAvTransportSimpleAction(dev, "Pause") }
            }
        })
        remoteBtnRow.addView(makeRemoteBtn(tr(context, "إيقاف", "Arrêter", "Stop"), "#CCDC2626") {
            connectedDevice?.let { dev ->
                scope.launch(Dispatchers.IO) {
                    sendAvTransportSimpleAction(dev, "Stop")
                    connectedDevice = null
                    withContext(Dispatchers.Main) {
                        remoteControlsBox.visibility = View.GONE
                        Toast.makeText(
                            context,
                            tr(context, "تم إيقاف البث على التلفاز", "Diffusion arrêtée", "Stopped casting"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        })
        remoteControlsBox.addView(remoteBtnRow)
        root.addView(remoteControlsBox)

        fun refreshRemoteBox() {
            val active = connectedDevice
            if (active != null) {
                remoteControlsBox.visibility = View.VISIBLE
                tvRemoteStatus.text = tr(
                    context,
                    "متصل بالتلفاز: ${active.name}",
                    "Connecté à : ${active.name}",
                    "Connected to: ${active.name}"
                )
            } else {
                remoteControlsBox.visibility = View.GONE
            }
        }
        refreshRemoteBox()

        // Discovered Smart TVs section
        val scanStatusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val scanSpinner = ProgressBar(context).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
        }
        val tvScanStatus = TextView(context).apply {
            text = tr(
                context,
                "جاري البحث عن أجهزة التلفاز على شبكة Wi-Fi...",
                "Recherche de téléviseurs sur le Wi-Fi...",
                "Scanning Wi-Fi for Smart TVs..."
            )
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = fontReg
        }
        scanStatusRow.addView(scanSpinner)
        scanStatusRow.addView(tvScanStatus)
        root.addView(scanStatusRow)

        val devicesListContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        root.addView(devicesListContainer)

        fun runDiscovery() {
            scanJob?.cancel()
            devicesListContainer.removeAllViews()
            scanSpinner.visibility = View.VISIBLE
            tvScanStatus.text = tr(
                context,
                "جاري البحث عن أجهزة التلفاز على شبكة Wi-Fi...",
                "Recherche de téléviseurs sur le Wi-Fi...",
                "Scanning Wi-Fi for Smart TVs..."
            )
            scanJob = scope.launch {
                val found = withContext(Dispatchers.IO) { discoverDlnaDevices(context) }
                scanSpinner.visibility = View.GONE
                devicesListContainer.removeAllViews()
                if (found.isEmpty()) {
                    tvScanStatus.text = tr(
                        context,
                        "لم يتم العثور على تلفاز DLNA تلقائياً — يمكنك استخدام الخيارات السريعة بالأسفل",
                        "Aucune TV DLNA détectée — utilisez les options rapides ci-dessous",
                        "No DLNA Smart TV found automatically — use the quick options below"
                    )
                } else {
                    tvScanStatus.text = tr(
                        context,
                        "الأجهزة المتاحة على شبكتك (${found.size})",
                        "Appareils trouvés sur votre réseau (${found.size})",
                        "Available Smart TVs on Wi-Fi (${found.size})"
                    )
                    found.forEach { dev ->
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(14), dp(12), dp(14), dp(12))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(13).toFloat()
                                setColor(Color.parseColor("#141926"))
                                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = dp(8) }
                        }
                        row.addView(ImageView(context).apply {
                            setImageResource(R.drawable.ic_ui_cast)
                            setColorFilter(Color.parseColor("#38BDF8"))
                            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                                marginEnd = dp(12)
                            }
                        })
                        val infoCol = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        infoCol.addView(TextView(context).apply {
                            text = dev.name
                            setTextColor(Color.WHITE)
                            textSize = 14f
                            typeface = fontBold
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        infoCol.addView(TextView(context).apply {
                            text = listOf(dev.manufacturer, dev.host).filter { it.isNotBlank() }.joinToString(" • ")
                            setTextColor(Color.parseColor("#7D899C"))
                            textSize = 11f
                            typeface = fontReg
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        row.addView(infoCol)
                        row.addView(TextView(context).apply {
                            text = tr(context, "بث الآن", "Diffuser", "Cast")
                            setTextColor(Color.WHITE)
                            textSize = 11.5f
                            typeface = fontBold
                            setPadding(dp(12), dp(6), dp(12), dp(6))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(Color.parseColor("#E50914"))
                            }
                        })
                        row.setOnClickListener {
                            if (media.streamUrl.isBlank() || isOfflineLocal) {
                                Toast.makeText(
                                    context,
                                    tr(
                                        context,
                                        "للملفات المحلية استخدم خيار البث عبر الشاشة اللاسلكية أو تطبيق بث خارجي",
                                        "Pour les fichiers locaux, utilisez l'écran sans fil ou une app de diffusion",
                                        "For local files, use Wireless Display or External Cast App below"
                                    ),
                                    Toast.LENGTH_LONG
                                ).show()
                                return@setOnClickListener
                            }
                            Toast.makeText(
                                context,
                                tr(context, "جاري الإرسال إلى ${dev.name}...", "Envoi vers ${dev.name}...", "Casting to ${dev.name}..."),
                                Toast.LENGTH_SHORT
                            ).show()
                            scope.launch(Dispatchers.IO) {
                                val ok = castUrlToDlnaDevice(dev, media)
                                withContext(Dispatchers.Main) {
                                    if (ok) {
                                        connectedDevice = dev
                                        refreshRemoteBox()
                                        Toast.makeText(
                                            context,
                                            tr(context, "بدأ التشغيل على ${dev.name}", "Lecture sur ${dev.name}", "Now playing on ${dev.name}"),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            tr(
                                                context,
                                                "تعذّر الإرسال المباشر لهذا التلفاز — جرّب خيار تطبيق البث الخارجي",
                                                "Échec DLNA — essayez l'application de diffusion externe",
                                                "Direct DLNA failed — try External Cast App below"
                                            ),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }
                        devicesListContainer.addView(row)
                    }
                }
            }
        }
        btnRescan.setOnClickListener { runDiscovery() }
        runDiscovery()

        // Divider + Quick Cast Options
        root.addView(View(context).apply {
            setBackgroundColor(Color.parseColor("#18FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                bottomMargin = dp(12)
            }
        })

        fun addQuickOption(title: String, subtitle: String, accentHex: String, onClick: () -> Unit) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#111520"))
                    setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(accentHex))
                }
                layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(12) }
            }
            row.addView(dot)
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = fontBold
            })
            col.addView(TextView(context).apply {
                text = subtitle
                setTextColor(Color.parseColor("#8A94A6"))
                textSize = 11f
                typeface = fontReg
            })
            row.addView(col)
            row.setOnClickListener { onClick() }
            root.addView(row)
        }

        // Option 1: External Cast / Smart TV App (Web Video Caster, BubbleUPnP, LocalCast, VLC)
        addQuickOption(
            title = tr(context, "البث عبر تطبيق خارجي (Web Video Caster / VLC)", "Diffuser via application externe", "Cast via External App (Web Video Caster / VLC)"),
            subtitle = tr(context, "يرسل رابط البث مع ترويسات الحماية مباشرة لأي تلفاز أو Chromecast", "Envoie le flux protégé vers Chromecast ou Smart TV", "Sends stream + headers to Chromecast, Fire TV, or Smart TV"),
            accentHex = "#E50914"
        ) {
            if (media.streamUrl.isBlank()) {
                Toast.makeText(
                    context,
                    tr(context, "يرجى انتظار بدء تشغيل الفيديو أولاً", "Veuillez attendre le chargement du flux", "Please wait for the stream to load first"),
                    Toast.LENGTH_SHORT
                ).show()
                return@addQuickOption
            }
            launchExternalCastIntent(context, media)
            dialog.dismiss()
        }

        // Option 2: System Wireless Display / Smart View / Screen Cast
        addQuickOption(
            title = tr(context, "شاشة لاسلكية / Smart View / Chromecast", "Écran sans fil / Smart View / Cast", "Wireless Display / Smart View / Cast"),
            subtitle = tr(context, "فتح إعدادات البث اللاسلكي الأصلية للنظام", "Ouvrir les paramètres de diffusion système", "Open system wireless cast & screen mirroring"),
            accentHex = "#38BDF8"
        ) {
            openSystemCastSettings(context)
            dialog.dismiss()
        }

        // Option 3: Copy Direct Stream Link (if online URL)
        if (media.streamUrl.startsWith("http", ignoreCase = true)) {
            addQuickOption(
                title = tr(context, "نسخ رابط البث المباشر", "Copier le lien du flux", "Copy Direct Stream URL"),
                subtitle = tr(context, "للصقه في مشغل التلفاز أو تطبيق البث المفضل لديك", "À coller dans le lecteur de votre TV", "Paste into your TV player or casting app"),
                accentHex = "#22C55E"
            ) {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("ReyzoStream", media.streamUrl))
                Toast.makeText(
                    context,
                    tr(context, "تم نسخ رابط البث بنجاح", "Lien copié avec succès", "Stream URL copied"),
                    Toast.LENGTH_SHORT
                ).show()
                dialog.dismiss()
            }
        }

        val scroll = ScrollView(context).apply { addView(root) }
        dialog.setContentView(scroll)
        dialog.show()
    }

    private fun openSystemCastSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (started) return
        }
        Toast.makeText(
            context,
            tr(context, "افتح إعدادات البث اللاسلكي من شريط الإشعارات", "Ouvrez Cast depuis le panneau rapide", "Open Cast from Quick Settings"),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun launchExternalCastIntent(context: Context, media: CastMediaRequest) {
        val cleanUrl = media.streamUrl.substringBefore("|Referer=").trim()
        val mime = when {
            cleanUrl.contains(".m3u8", true) || cleanUrl.contains("/hls/", true) -> "application/x-mpegURL"
            cleanUrl.contains(".mpd", true) -> "application/dash+xml"
            else -> "video/*"
        }
        val uri = if (cleanUrl.startsWith("/")) Uri.fromFile(java.io.File(cleanUrl)) else Uri.parse(cleanUrl)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            putExtra("title", media.title)
            putExtra("secure_uri", true)
            if (media.headers.isNotEmpty()) {
                val headerArray = ArrayList<String>()
                val bundle = android.os.Bundle()
                media.headers.forEach { (k, v) ->
                    headerArray.add(k)
                    headerArray.add(v)
                    bundle.putString(k, v)
                }
                putExtra("headers", headerArray.toTypedArray())
                putExtra("android.media.intent.extra.HTTP_HEADERS", bundle)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(
                    intent,
                    tr(context, "اختر تطبيق البث إلى التلفاز", "Choisir l'application de diffusion", "Choose Cast App")
                )
            )
        }.onFailure {
            Toast.makeText(
                context,
                tr(context, "لم يتم العثور على تطبيق بث مثبت", "Aucune application de diffusion trouvée", "No casting app installed"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun discoverDlnaDevices(context: Context): List<CastDevice> {
        val locations = LinkedHashSet<String>()
        var multicastLock: WifiManager.MulticastLock? = null
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = runCatching {
                wm?.createMulticastLock("reyzo_dlna_cast")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            val searchTargets = listOf(
                "urn:schemas-upnp-org:service:AVTransport:1",
                "urn:schemas-upnp-org:device:MediaRenderer:1"
            )
            DatagramSocket().use { socket ->
                socket.soTimeout = 1300
                socket.broadcast = true
                val group = InetAddress.getByName("239.255.255.250")
                for (st in searchTargets) {
                    val msg = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: 239.255.255.250:1900\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 2\r\n")
                        append("ST: $st\r\n\r\n")
                    }.toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(msg, msg.size, group, 1900)
                    runCatching { socket.send(packet) }
                }

                val buf = ByteArray(4096)
                val deadline = System.currentTimeMillis() + 2100L
                while (System.currentTimeMillis() < deadline) {
                    val recv = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(recv)
                        val resp = String(recv.data, 0, recv.length, Charsets.UTF_8)
                        val locLine = resp.lineSequence()
                            .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()
                        if (!locLine.isNullOrBlank() && locLine.startsWith("http", ignoreCase = true)) {
                            locations.add(locLine)
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "DLNA SSDP scan note: ${e.message}")
        } finally {
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }

        val devices = ArrayList<CastDevice>()
        val seenControlUrls = HashSet<String>()
        for (loc in locations) {
            val dev = parseDlnaDeviceDescription(loc) ?: continue
            if (seenControlUrls.add(dev.controlUrl)) {
                devices.add(dev)
            }
        }
        return devices
    }

    private fun parseDlnaDeviceDescription(locationUrl: String): CastDevice? {
        return runCatching {
            val req = Request.Builder().url(locationUrl).get().build()
            val xml = castHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
            if (xml.isBlank() || !xml.contains("AVTransport", ignoreCase = true)) return null

            val friendlyName = Regex("<friendlyName>(.*?)</friendlyName>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val manufacturer = Regex("<manufacturer>(.*?)</manufacturer>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val serviceMatch = Regex(
                "<service>.*?AVTransport:1.*?</service>",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(xml)?.value ?: return null

            val rawControl = Regex("<controlURL>(.*?)</controlURL>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(serviceMatch)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (rawControl.isBlank()) return null

            val base = URL(locationUrl)
            val resolvedControl = URL(base, rawControl).toString()
            CastDevice(
                id = resolvedControl,
                name = friendlyName.ifBlank { "Smart TV (${base.host})" },
                manufacturer = manufacturer,
                controlUrl = resolvedControl,
                host = base.host
            )
        }.getOrNull()
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun castUrlToDlnaDevice(device: CastDevice, media: CastMediaRequest): Boolean {
        return try {
            val cleanUrl = media.streamUrl.substringBefore("|Referer=").trim()
            val mime = when {
                cleanUrl.contains(".m3u8", true) || cleanUrl.contains("/hls/", true) -> "application/vnd.apple.mpegurl"
                cleanUrl.contains(".ts", true) -> "video/mp2t"
                else -> "video/mp4"
            }
            val safeTitle = xmlEscape(media.title.ifBlank { "REYZO TV" })
            val safeUrl = xmlEscape(cleanUrl)
            val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"><item id="0" parentID="-1" restricted="1"><dc:title>$safeTitle</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:$mime:*">$safeUrl</res></item></DIDL-Lite>"""
            val escapedDidl = xmlEscape(didl)

            val setUriSoap = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
      <InstanceID>0</InstanceID>
      <CurrentURI>$safeUrl</CurrentURI>
      <CurrentURIMetaData>$escapedDidl</CurrentURIMetaData>
    </u:SetAVTransportURI>
  </s:Body>
</s:Envelope>"""

            val setOk = postSoapAction(device.controlUrl, "SetAVTransportURI", setUriSoap)
            if (!setOk) return false
            sendAvTransportSimpleAction(device, "Play")
        } catch (e: Exception) {
            Log.w(TAG, "DLNA cast error: ${e.message}")
            false
        }
    }

    private fun sendAvTransportSimpleAction(device: CastDevice, action: String): Boolean {
        val extraParam = if (action == "Play") "<Speed>1</Speed>" else ""
        val soap = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:$action xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
      <InstanceID>0</InstanceID>
      $extraParam
    </u:$action>
  </s:Body>
</s:Envelope>"""
        return postSoapAction(device.controlUrl, action, soap)
    }

    private fun postSoapAction(controlUrl: String, action: String, bodyXml: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(controlUrl)
                .header("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#$action\"")
                .header("Content-Type", "text/xml; charset=\"utf-8\"")
                .post(bodyXml.toRequestBody("text/xml; charset=utf-8".toMediaType()))
                .build()
            castHttpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}
