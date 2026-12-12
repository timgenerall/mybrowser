package com.aboba.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    // ВСТАВЬ СВОЙ КЛЮЧ GROQ СЮДА:
    private val GROQ_API_KEY = "ВСТАВЬ_СЮДА_СВОЙ_GROQ_API_КЛЮЧ"

    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var goBtn: Button
    private lateinit var aiBtn: Button
    private lateinit var aiPanel: View
    private lateinit var aiInput: EditText
    private lateinit var aiSend: Button
    private lateinit var aiClose: Button
    private lateinit var aiOutput: TextView
    private lateinit var progress: ProgressBar

    private val groq by lazy { GroqClient(GROQ_API_KEY) }
    private var lastPageText: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        addressBar = findViewById(R.id.addressBar)
        goBtn = findViewById(R.id.goBtn)
        aiBtn = findViewById(R.id.aiBtn)
        aiPanel = findViewById(R.id.aiPanel)
        aiInput = findViewById(R.id.aiInput)
        aiSend = findViewById(R.id.aiSend)
        aiClose = findViewById(R.id.aiClose)
        aiOutput = findViewById(R.id.aiOutput)
        progress = findViewById(R.id.progress)

        setupWebView()
        setupControls()

        loadUrlOrSearch("https://duckduckgo.com")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
        webView.settings.builtInZoomControls = true
        webView.settings.displayZoomControls = false
        webView.settings.userAgentString = webView.settings.userAgentString + " abobaBrowser/1.0"

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return false // грузим внутри WebView
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                progress.visibility = View.VISIBLE
                if (url != null) addressBar.setText(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progress.visibility = View.GONE
                // Забираем небольшой текстовый контекст страницы для AI
                view?.evaluateJavascript(
                    "(function(){return document.body ? document.body.innerText.slice(0,4000) : '';})()"
                ) { value ->
                    lastPageText = value
                        ?.removePrefix("\"")
                        ?.removeSuffix("\"")
                        ?.replace("\\n", "\n")
                        ?.replace("\\t", " ")
                        ?: ""
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
    }

    private fun setupControls() {
        goBtn.setOnClickListener { loadUrlOrSearch(addressBar.text.toString()) }

        addressBar.setOnEditorActionListener { _: TextView, actionId: Int, event: KeyEvent? ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE || enter) {
                loadUrlOrSearch(addressBar.text.toString())
                true
            } else false
        }

        aiBtn.setOnClickListener {
            aiPanel.visibility = if (aiPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        aiClose.setOnClickListener { aiPanel.visibility = View.GONE }

        aiSend.setOnClickListener { sendAiQuestion() }
        aiInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendAiQuestion(); true
            } else false
        }
    }

    private fun loadUrlOrSearch(input: String) {
        val raw = input.trim()
        if (raw.isEmpty()) return

        val url = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> "https://duckduckgo.com/?q=" + android.net.Uri.encode(raw)
        }
        webView.loadUrl(url)
    }

    private fun sendAiQuestion() {
        val question = aiInput.text.toString().trim()
        if (question.isEmpty()) {
            Toast.makeText(this, "Введите вопрос для ИИ", Toast.LENGTH_SHORT).show()
            return
        }

        aiOutput.text = "Думаю..."
        aiSend.isEnabled = false

        lifecycleScope.launch {
            val answer = groq.ask(question, pageContext = lastPageText)
            aiOutput.text = answer
            aiSend.isEnabled = true
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            aiPanel.visibility == View.VISIBLE -> aiPanel.visibility = View.GONE
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }
}
