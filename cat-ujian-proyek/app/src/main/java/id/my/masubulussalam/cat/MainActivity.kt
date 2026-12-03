package id.my.masubulussalam.cat

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val ujianUrl = "https://cat.masubulussalam.my.id/adm/login"
    private val allowedHost = "cat.masubulussalam.my.id"

    // GANTI kode ini sebelum dibagikan ke pengawas
    private val kodePengawas = "1234"

    private lateinit var webView: WebView
    private lateinit var cover: LinearLayout
    private lateinit var pesan: TextView

    private var jumlah = 0
    private var terkunci = false
    // Deteksi aktif setelah peserta menyentuh layar pertama kali
    // (supaya dialog konfirmasi kunci layar tidak dihitung pelanggaran)
    private var aktif = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Android 12+: sembunyikan semua overlay/floating app selama ujian
        if (Build.VERSION.SDK_INT >= 31) {
            window.setHideOverlayWindows(true)
        }

        val root = FrameLayout(this)
        webView = WebView(this)
        webView.filterTouchesWhenObscured = true
        root.addView(webView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        cover = buatCover()
        cover.visibility = View.GONE
        root.addView(cover, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setContentView(root)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        webView.isLongClickable = false
        webView.setOnLongClickListener { true }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView, request: WebResourceRequest
            ): Boolean = request.url.host != allowedHost
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* diblokir */ }
        })

        if (savedInstanceState == null) webView.loadUrl(ujianUrl)
    }

    private fun buatCover(): LinearLayout {
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(48, 48, 48, 48)
            isClickable = true
        }
        pesan = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
        }
        val tombol = Button(this).apply {
            text = "Lanjutkan (kode pengawas)"
            setOnClickListener { mintaKode() }
        }
        ll.addView(pesan)
        ll.addView(tombol)
        return ll
    }

    private fun kunci(alasan: String) {
        if (terkunci) return
        terkunci = true
        jumlah++
        pesan.text = "Pelanggaran terdeteksi:\n$alasan\n\nTotal: $jumlah kali.\nPanggil pengawas."
        cover.visibility = View.VISIBLE
        webView.visibility = View.INVISIBLE
    }

    private fun mintaKode() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Kode pengawas"
        }
        AlertDialog.Builder(this)
            .setTitle("Kode pengawas")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                if (input.text.toString() == kodePengawas) {
                    terkunci = false
                    cover.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                } else {
                    Toast.makeText(this, "Kode salah", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    // Deteksi sentuhan yang diterima saat ada jendela lain di atas aplikasi
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) aktif = true
        if (aktif && !terkunci) {
            val tertutup = (ev.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0 ||
                (Build.VERSION.SDK_INT >= 29 &&
                    (ev.flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0)
            if (tertutup) {
                kunci("Ada jendela lain di atas layar ujian")
                return true
            }
            if (isInMultiWindowMode) {
                kunci("Mode jendela ganda terdeteksi")
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    // Jendela lain (pop-up view, floating app yang bisa fokus) mengambil fokus
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
        else if (aktif) kunci("Jendela lain mengambil fokus")
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        try { startLockTask() } catch (_: Exception) {}
        if (aktif && isInMultiWindowMode) kunci("Mode jendela ganda terdeteksi")
    }

    override fun onStop() {
        super.onStop()
        if (aktif) kunci("Aplikasi ujian ditinggalkan")
    }

    private fun hideSystemBars() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }
}
