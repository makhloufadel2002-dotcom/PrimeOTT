package com.primeott.app.presentation.auth

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.primeott.app.R
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class RegisterActivity : AppCompatActivity() {

    private var isPasswordVisible = false
    private var selectedImageUri: Uri? = null
    private var selectedDefaultAvatar: String? = "👑"

    private lateinit var ivProfileAvatar: ImageView
    private lateinit var tvEmojiAvatarOverlay: TextView
    private lateinit var btnRemoveProfilePic: TextView
    private lateinit var tvRegMessageBanner: TextView

    private val mainHandler = Handler(Looper.getMainLooper())
    private val workerUrl = com.primeott.app.core.AppConfig.REYZO_API_URL
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data
            if (uri != null) {
                selectedImageUri = uri
                selectedDefaultAvatar = null
                tvEmojiAvatarOverlay.visibility = View.GONE
                ivProfileAvatar.visibility = View.VISIBLE
                ivProfileAvatar.setPadding(0, 0, 0, 0)
                ivProfileAvatar.setImageURI(uri)
                btnRemoveProfilePic.visibility = View.VISIBLE
            }
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.primeott.app.presentation.common.LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register_royal)
        val registerScrollContent = findViewById<View>(R.id.registerScrollContent)
        val registerMainCard = findViewById<View>(R.id.registerMainCard)
        registerMainCard?.background = com.primeott.app.presentation.common.LiquidGlassDrawable(
            cornerRadiusPx = 26f * resources.displayMetrics.density,
            style = com.primeott.app.presentation.common.LiquidGlassDrawable.Style.AUTH_SHEET,
            strokeWidthPx = (1.25f * resources.displayMetrics.density).coerceAtLeast(2f)
        )
        AuthUiHelper.applyResponsiveAuthLayout(
            activity = this,
            scrollContent = registerScrollContent,
            cardView = registerMainCard
        )
        com.primeott.app.presentation.common.KeyboardInsetsHelper.attachScrollableImeSupport(
            scrollContainer = registerScrollContent?.parent as? View,
            scrollContent = registerScrollContent
        )

        ivProfileAvatar = findViewById(R.id.ivProfileAvatar)
        tvEmojiAvatarOverlay = findViewById(R.id.tvEmojiAvatarOverlay)
        btnRemoveProfilePic = findViewById(R.id.btnRemoveProfilePic)
        tvRegMessageBanner = findViewById(R.id.tvRegMessageBanner)

        val flProfilePictureContainer = findViewById<FrameLayout>(R.id.flProfilePictureContainer)
        val btnUploadProfilePic = findViewById<TextView>(R.id.btnUploadProfilePic)

        val etFullName = findViewById<EditText>(R.id.etRegFullName)
        val etUsername = findViewById<EditText>(R.id.etRegUsername)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etPassword = findViewById<EditText>(R.id.etRegPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etRegConfirmPassword)
        val btnToggleRegPassword = findViewById<TextView>(R.id.btnToggleRegPassword)
        val cbAgreeTerms = findViewById<CheckBox>(R.id.cbAgreeTerms)

        val btnCreateAccountSubmit = findViewById<Button>(R.id.btnCreateAccountSubmit)
        val btnRegGoogleSignIn = findViewById<View>(R.id.btnRegGoogleSignIn)
        val tvAlreadyHaveAccountLogin = findViewById<TextView>(R.id.tvAlreadyHaveAccountLogin)
        val btnTopBackToLogin = findViewById<TextView>(R.id.btnTopBackToLogin)
        val tvContactSupport = findViewById<TextView>(R.id.tvContactSupport)
        val tvPrivacyPolicy = findViewById<TextView>(R.id.tvPrivacyPolicy)

        listOf(
            btnCreateAccountSubmit,
            btnRegGoogleSignIn,
            btnUploadProfilePic,
            tvAlreadyHaveAccountLogin,
            btnTopBackToLogin,
            tvContactSupport,
            tvPrivacyPolicy
        ).forEach { v ->
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(v, scaleOnFocus = 1.03f, cornerRadiusDp = 14f)
        }

        com.primeott.app.presentation.common.LocaleHelper.applyLayoutDirection(this)
        val curLang = com.primeott.app.data.remote.SessionManager.getLanguage(this)
        listOf(
            "ar" to findViewById<TextView>(R.id.btnLangAr),
            "fr" to findViewById<TextView>(R.id.btnLangFr),
            "en" to findViewById<TextView>(R.id.btnLangEn)
        ).forEach { (code, tv) ->
            val isSelected = curLang.equals(code, ignoreCase = true)
            tv?.setBackgroundResource(if (isSelected) R.drawable.wt_bg_lang_pill_active else 0)
            tv?.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#94A3B8"))
            tv?.setOnClickListener {
                if (!curLang.equals(code, ignoreCase = true)) {
                    com.primeott.app.presentation.common.LocaleHelper.setAppLanguage(
                        this@RegisterActivity,
                        code,
                        restartToMain = false,
                        hostActivity = this@RegisterActivity
                    )
                }
            }
        }

        val openAvatarMenu = View.OnClickListener {
            val options = arrayOf(
                getString(R.string.profile_avatar_pick),
                "👑 اختيار أفاتار افتراضي (Choose Default Avatar)",
                getString(R.string.profile_avatar_remove)
            )
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.profile_avatar_title))
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> {
                            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                            galleryLauncher.launch(intent)
                        }
                        1 -> showDefaultAvatarPicker()
                        2 -> removeProfilePicture()
                    }
                }
                .setNegativeButton(getString(R.string.common_close), null)
                .show()
        }
        flProfilePictureContainer.setOnClickListener(openAvatarMenu)
        btnUploadProfilePic.setOnClickListener(openAvatarMenu)
        btnRemoveProfilePic.setOnClickListener { removeProfilePicture() }

        btnToggleRegPassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            val type = if (isPasswordVisible) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            etPassword.inputType = type
            etConfirmPassword.inputType = type
            btnToggleRegPassword.text = if (isPasswordVisible) getString(R.string.common_hide) else getString(R.string.common_show)
            etPassword.setSelection(etPassword.text.length)
        }

        btnCreateAccountSubmit.setOnClickListener {
            if (!isInternetAvailable()) {
                showSystemMessage(getString(R.string.common_no_internet), isError = true)
                return@setOnClickListener
            }

            val fullName = etFullName.text.toString().trim()
            val username = etUsername.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()
            val confirmPassword = etConfirmPassword.text.toString()

            if (fullName.isEmpty() || username.isEmpty() || email.isEmpty()) {
                showSystemMessage(getString(R.string.auth_reg_fill_fields), isError = true)
                return@setOnClickListener
            }

            if (username.length < 3) {
                showSystemMessage(getString(R.string.auth_reg_user_short), isError = true)
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                showSystemMessage(getString(R.string.auth_reg_email_invalid), isError = true)
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                showSystemMessage(getString(R.string.auth_err_enter_pass), isError = true)
                return@setOnClickListener
            }

            if (password.length < 6) {
                val lang = com.primeott.app.data.remote.SessionManager.getLanguage(this)
                showSystemMessage(
                    when (lang) {
                        "fr" -> "Le mot de passe doit contenir au moins 6 caractères"
                        "en" -> "Password must be at least 6 characters"
                        else -> "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
                    },
                    isError = true
                )
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                showSystemMessage(getString(R.string.auth_forgot_pass_mismatch), isError = true)
                return@setOnClickListener
            }

            if (!cbAgreeTerms.isChecked) {
                showSystemMessage(getString(R.string.auth_reg_accept_terms), isError = true)
                return@setOnClickListener
            }

            val prefs = getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
            val usersArr = JSONArray(prefs.getString("registered_users", "[]"))

            btnCreateAccountSubmit.isEnabled = false
            val curAppLang = com.primeott.app.data.remote.SessionManager.getLanguage(this)
            btnCreateAccountSubmit.text = when (curAppLang) {
                "fr" -> "Envoi du code..."
                "en" -> "Sending code..."
                else -> "جارٍ إرسال رمز التوثيق..."
            }

            val avatarVal = selectedDefaultAvatar ?: "👑"
            val photoUriVal = selectedImageUri?.toString() ?: ""
            val refCodeInput = findViewById<EditText>(R.id.etRegReferralCode)?.text?.toString()?.trim().orEmpty()
                .removePrefix("@")
            val androidDeviceId = runCatching {
                android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val newUser = JSONObject().apply {
                put("fullName", fullName)
                put("username", username)
                put("email", email.lowercase(java.util.Locale.US))
                put("password", password)
                put("hasPassword", true)
                put("avatar", avatarVal)
                put("photoUri", photoUriVal)
                put("prefQualityIdx", 0)
                put("notifEnabled", true)
                put("voiceClear", true)
                put("autoAudio", true)
                put("appLang", curAppLang)
                if (refCodeInput.isNotBlank()) put("referralCode", refCodeInput)
                if (androidDeviceId.isNotBlank()) put("deviceId", androidDeviceId)
            }

            Thread {
                var ok = false
                var maskedEmail = email
                var errMsg = ""
                var errType = ""
                try {
                    val req = Request.Builder()
                        .url("$workerUrl/auth/register/send-code")
                        .post(newUser.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string() ?: ""
                        val j = runCatching { JSONObject(bodyStr) }.getOrNull()
                        if (resp.isSuccessful && j?.optBoolean("success", false) == true) {
                            ok = true
                            maskedEmail = j.optString("maskedEmail", email)
                        } else {
                            errType = j?.optString("errorType", "") ?: ""
                            errMsg = j?.optString("message", "") ?: ""
                        }
                    }
                } catch (_: Exception) {
                    errMsg = getString(R.string.common_no_internet)
                }

                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    btnCreateAccountSubmit.isEnabled = true
                    btnCreateAccountSubmit.text = getString(R.string.auth_register_cta)

                    if (ok) {
                        showEmailVerificationBottomSheet(newUser, maskedEmail, prefs, usersArr)
                    } else {
                        val localizedErr = when (errType) {
                            "EMAIL_EXISTS" -> getString(R.string.auth_reg_email_exists)
                            "USERNAME_EXISTS" -> getString(R.string.auth_reg_user_exists)
                            else -> errMsg.ifBlank {
                                when (curAppLang) {
                                    "fr" -> "Impossible d'envoyer le code de vérification"
                                    "en" -> "Could not send verification code"
                                    else -> "تعذّر إرسال رمز التوثيق، حاول مجدداً"
                                }
                            }
                        }
                        showSystemMessage(localizedErr, isError = true)
                    }
                }
            }.start()
        }

        btnRegGoogleSignIn.setOnClickListener {
            if (!isInternetAvailable()) {
                showSystemMessage(getString(R.string.common_no_internet), isError = true)
                return@setOnClickListener
            }
            lifecycleScope.launch {
                when (val res = GoogleCredentialAuthHelper.signInWithGoogle(this@RegisterActivity)) {
                    is GoogleAuthResult.Success -> {
                        startActivity(Intent(this@RegisterActivity, LoginActivity::class.java).apply {
                            putExtra("google_email", res.email)
                            putExtra("google_id_token", res.idToken)
                            putExtra("google_display_name", res.displayName)
                            putExtra("google_photo_url", res.profilePictureUrl)
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        })
                        finish()
                    }
                    GoogleAuthResult.Cancelled -> {
                        showSystemMessage(getString(R.string.auth_google_cancelled), isError = false)
                    }
                    GoogleAuthResult.NoAccount -> {
                        showSystemMessage(getString(R.string.auth_google_no_account), isError = true)
                    }
                    GoogleAuthResult.MissingClientId -> {
                        showSystemMessage(getString(R.string.auth_google_missing_client_id), isError = true)
                    }
                    is GoogleAuthResult.Error -> {
                        showSystemMessage(getString(R.string.auth_google_error, res.message), isError = true)
                    }
                }
            }
        }
        tvAlreadyHaveAccountLogin.setOnClickListener { finish() }
        btnTopBackToLogin.setOnClickListener { finish() }
        tvContactSupport.setOnClickListener {
            AuthUiHelper.showSupportBottomSheet(this)
        }
        tvPrivacyPolicy.setOnClickListener {
            AuthUiHelper.showPrivacyBottomSheet(this)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        AuthUiHelper.applyResponsiveAuthLayout(
            activity = this,
            scrollContent = findViewById(R.id.registerScrollContent),
            cardView = findViewById(R.id.registerMainCard)
        )
    }

    private fun showEmailVerificationBottomSheet(
        newUser: JSONObject,
        maskedEmail: String,
        prefs: android.content.SharedPreferences,
        usersArr: JSONArray
    ) {
        val lang = com.primeott.app.data.remote.SessionManager.getLanguage(this)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "fr" -> fr; "en" -> en; else -> ar }
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = runCatching { androidx.core.content.res.ResourcesCompat.getFont(this, R.font.product_sans_bold) }.getOrNull()
            ?: android.graphics.Typeface.DEFAULT_BOLD
        val fontReg = runCatching { androidx.core.content.res.ResourcesCompat.getFont(this, R.font.product_sans_egular) }.getOrNull()
            ?: android.graphics.Typeface.DEFAULT

        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        sheet.setCancelable(true)
        sheet.setOnShowListener {
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }
        sheet.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(this@RegisterActivity)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#131A2B"), Color.parseColor("#080B14"))
            ).apply {
                cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(22), dp(14), dp(22), dp(28))
        }

        // Handle bar
        root.addView(View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#38FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { bottomMargin = dp(18) }
        })

        // Mail shield badge
        root.addView(TextView(this).apply {
            text = "✉️"
            textSize = 30f
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.parseColor("#24E50914"))
                setStroke(dp(1), Color.parseColor("#66E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(14) }
        })

        root.addView(TextView(this).apply {
            text = tr("توثيق البريد الإلكتروني", "Vérification de l'e-mail", "Verify Your Email")
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = fontBold
            gravity = android.view.Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = tr(
                "أرسلنا رمز تحقق من 6 أرقام إلى $maskedEmail\nأدخل الرمز لفتح حسابك الجديد.",
                "Un code à 6 chiffres a été envoyé à $maskedEmail\nEntrez-le pour activer votre compte.",
                "We sent a 6-digit verification code to $maskedEmail\nEnter it below to open your account."
            )
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            typeface = fontReg
            gravity = android.view.Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(18)
            }
        })

        val etCode = EditText(this).apply {
            hint = "000000"
            setHintTextColor(Color.parseColor("#475569"))
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = fontBold
            letterSpacing = 0.35f
            gravity = android.view.Gravity.CENTER
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(6))
            isSingleLine = true
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#111827"))
                setStroke(dp(1), Color.parseColor("#44E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        root.addView(etCode)

        val tvOtpStatus = TextView(this).apply {
            textSize = 12.5f
            typeface = fontReg
            gravity = android.view.Gravity.CENTER
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        root.addView(tvOtpStatus)

        val btnVerify = Button(this).apply {
            text = tr("تأكيد وفتح الحساب", "Vérifier et créer le compte", "Verify & Create Account")
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = fontBold
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { bottomMargin = dp(10) }
        }
        root.addView(btnVerify)

        val btnResend = TextView(this).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            typeface = fontBold
            gravity = android.view.Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(6))
            isEnabled = false
        }
        root.addView(btnResend)

        var resendTimer: android.os.CountDownTimer? = null
        fun startResendCooldown(sec: Long = 30L) {
            resendTimer?.cancel()
            btnResend.isEnabled = false
            btnResend.setTextColor(Color.parseColor("#64748B"))
            resendTimer = object : android.os.CountDownTimer(sec * 1000L, 1000L) {
                override fun onTick(ms: Long) {
                    val s = (ms / 1000L).coerceAtLeast(1)
                    btnResend.text = tr("إعادة إرسال الرمز بعد ${s}ث", "Renvoyer le code dans ${s}s", "Resend code in ${s}s")
                }
                override fun onFinish() {
                    btnResend.isEnabled = true
                    btnResend.setTextColor(Color.parseColor("#38BDF8"))
                    btnResend.text = tr("إعادة إرسال الرمز ↻", "Renvoyer le code ↻", "Resend Code ↻")
                }
            }.start()
        }
        startResendCooldown(30L)

        btnResend.setOnClickListener {
            if (!isInternetAvailable()) {
                tvOtpStatus.visibility = View.VISIBLE
                tvOtpStatus.setTextColor(Color.parseColor("#FF8A80"))
                tvOtpStatus.text = getString(R.string.common_no_internet)
                return@setOnClickListener
            }
            btnResend.isEnabled = false
            btnResend.text = tr("جارٍ الإرسال...", "Envoi...", "Sending...")
            Thread {
                var resentOk = false
                var err = ""
                var waitS = 30L
                try {
                    val req = Request.Builder()
                        .url("$workerUrl/auth/register/send-code")
                        .post(newUser.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val j = runCatching { JSONObject(resp.body?.string() ?: "") }.getOrNull()
                        if (resp.isSuccessful && j?.optBoolean("success", false) == true) {
                            resentOk = true
                        } else {
                            err = j?.optString("message", "") ?: ""
                            waitS = j?.optLong("retryAfterSeconds", 30L) ?: 30L
                        }
                    }
                } catch (_: Exception) {
                    err = getString(R.string.common_no_internet)
                }
                mainHandler.post {
                    if (!sheet.isShowing || isFinishing || isDestroyed) return@post
                    tvOtpStatus.visibility = View.VISIBLE
                    if (resentOk) {
                        tvOtpStatus.setTextColor(Color.parseColor("#34D399"))
                        tvOtpStatus.text = tr("تم إرسال رمز جديد إلى بريدك ✓", "Nouveau code envoyé ✓", "New verification code sent ✓")
                        startResendCooldown(30L)
                    } else {
                        tvOtpStatus.setTextColor(Color.parseColor("#FF8A80"))
                        tvOtpStatus.text = err.ifBlank { tr("تعذّر إعادة الإرسال", "Échec de l'envoi", "Could not resend code") }
                        startResendCooldown(waitS.coerceIn(5L, 60L))
                    }
                }
            }.start()
        }

        btnVerify.setOnClickListener {
            val code = etCode.text.toString().trim()
            if (code.length != 6 || !code.all { it.isDigit() }) {
                tvOtpStatus.visibility = View.VISIBLE
                tvOtpStatus.setTextColor(Color.parseColor("#FF8A80"))
                tvOtpStatus.text = tr("يرجى إدخال الرمز المكوّن من 6 أرقام", "Veuillez entrer le code à 6 chiffres", "Please enter the 6-digit code")
                return@setOnClickListener
            }
            if (!isInternetAvailable()) {
                tvOtpStatus.visibility = View.VISIBLE
                tvOtpStatus.setTextColor(Color.parseColor("#FF8A80"))
                tvOtpStatus.text = getString(R.string.common_no_internet)
                return@setOnClickListener
            }

            btnVerify.isEnabled = false
            btnVerify.text = getString(R.string.auth_reg_creating)
            tvOtpStatus.visibility = View.GONE

            val verifyPayload = JSONObject(newUser.toString()).apply {
                put("verificationCode", code)
            }

            Thread {
                var regOk = false
                var jwt = ""
                var errType = ""
                var errMsg = ""
                try {
                    val req = Request.Builder()
                        .url("$workerUrl/auth/register")
                        .post(verifyPayload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string() ?: ""
                        val j = runCatching { JSONObject(bodyStr) }.getOrNull()
                        if (resp.isSuccessful && j?.optBoolean("success", false) == true) {
                            regOk = true
                            jwt = j.optString("token", "")
                        } else {
                            errType = j?.optString("errorType", "") ?: ""
                            errMsg = j?.optString("message", "") ?: ""
                        }
                    }
                } catch (_: Exception) {
                    errMsg = getString(R.string.common_no_internet)
                }

                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    btnVerify.isEnabled = true
                    btnVerify.text = tr("تأكيد وفتح الحساب", "Vérifier et créer le compte", "Verify & Create Account")

                    if (regOk) {
                        resendTimer?.cancel()
                        if (jwt.isNotEmpty()) {
                            prefs.edit().putString("auth_jwt_token", jwt).apply()
                        }
                        usersArr.put(newUser)
                        prefs.edit().apply {
                            putString("registered_users", usersArr.toString())
                            putString("saved_username", newUser.optString("username"))
                            putString("saved_password", newUser.optString("password"))
                            apply()
                        }
                        sheet.dismiss()
                        Toast.makeText(
                            this@RegisterActivity,
                            tr("تم توثيق بريدك وإنشاء الحساب بنجاح ✓", "E-mail vérifié ! Compte créé avec succès ✓", "Email verified! Account created successfully ✓"),
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                    } else {
                        tvOtpStatus.visibility = View.VISIBLE
                        tvOtpStatus.setTextColor(Color.parseColor("#FF8A80"))
                        tvOtpStatus.text = when (errType) {
                            "INVALID_OTP" -> tr("رمز التوثيق غير صحيح، تحقق من بريدك", "Code incorrect, vérifiez votre e-mail", "Incorrect code, please check your email")
                            "OTP_EXPIRED" -> tr("انتهت صلاحية الرمز، اضغط إعادة الإرسال", "Code expiré, cliquez sur Renvoyer", "Code expired, tap Resend Code")
                            "OTP_MAX_ATTEMPTS" -> tr("تجاوزت المحاولات، اطلب رمزاً جديداً", "Trop d'essais, demandez un nouveau code", "Too many attempts, request a new code")
                            else -> errMsg.ifBlank { tr("تعذّر التحقق من الرمز", "Échec de la vérification", "Verification failed") }
                        }
                    }
                }
            }.start()
        }

        scroll.addView(root)
        com.primeott.app.presentation.common.KeyboardInsetsHelper.attachScrollableImeSupport(
            scrollContainer = scroll,
            scrollContent = root
        )
        sheet.setContentView(scroll)
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setOnDismissListener { resendTimer?.cancel() }
        sheet.show()
    }

    private fun showDefaultAvatarPicker() {
        val avatars = arrayOf("👑 الملكي (Royal)", "🦁 الأسد الذهبي", "⚽ نجم الملاعب", "🎬 عاشق السينما", "🦅 الصقر")
        val emojis = arrayOf("👑", "🦁", "⚽", "🎬", "🦅")
        AlertDialog.Builder(this)
            .setTitle("اختر الأفاتار الافتراضي (Choose Default Avatar)")
            .setItems(avatars) { _, which ->
                selectedDefaultAvatar = emojis[which]
                selectedImageUri = null
                ivProfileAvatar.visibility = View.GONE
                tvEmojiAvatarOverlay.visibility = View.VISIBLE
                tvEmojiAvatarOverlay.text = emojis[which]
                btnRemoveProfilePic.visibility = View.VISIBLE
            }
            .show()
    }

    private fun removeProfilePicture() {
        selectedImageUri = null
        selectedDefaultAvatar = null
        tvEmojiAvatarOverlay.visibility = View.GONE
        ivProfileAvatar.visibility = View.VISIBLE
        ivProfileAvatar.setPadding(36, 36, 36, 36)
        ivProfileAvatar.setImageResource(android.R.drawable.ic_menu_camera)
        btnRemoveProfilePic.visibility = View.GONE
    }

    private fun showSystemMessage(msg: String, isError: Boolean) {
        tvRegMessageBanner.visibility = View.VISIBLE
        tvRegMessageBanner.text = msg
        tvRegMessageBanner.setTextColor(if (isError) Color.parseColor("#FF8A80") else Color.parseColor("#00E676"))
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun isInternetAvailable(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }
}