package com.notestreak

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout

class MarkdownMathView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val webView: WebView
    private var isReady = false
    private var pendingMarkdown: String? = null

    init {
        webView = WebView(context).apply {
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setBackgroundColor(0x00000000) // Transparent
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }
        
        setupWebView()
        addView(webView)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        
        webView.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                isReady = true
                pendingMarkdown?.let { 
                    setMarkdown(it)
                    pendingMarkdown = null
                }
            }
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=0">
                <script src="https://cdn.jsdelivr.net/npm/marked/marked.min.js"></script>
                <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.8/dist/katex.min.css">
                <script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.8/dist/katex.min.js"></script>
                <script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.8/dist/contrib/auto-render.min.js"></script>
                <style>
                    body {
                        font-family: 'sans-serif';
                        color: #F8F8F8;
                        line-height: 1.6;
                        margin: 0;
                        padding: 0;
                        font-size: 16px;
                        word-wrap: break-word;
                    }
                    pre {
                        background-color: #08080B;
                        padding: 12px;
                        border-radius: 12px;
                        overflow-x: auto;
                        border: 1px solid #14FFFFFF;
                    }
                    code {
                        font-family: monospace;
                        background-color: #08080B;
                        padding: 2px 6px;
                        border-radius: 6px;
                        font-size: 14px;
                    }
                    pre code {
                        padding: 0;
                        background-color: transparent;
                    }
                    table {
                        width: 100%;
                        border-collapse: collapse;
                        margin-top: 12px;
                        margin-bottom: 12px;
                        border-radius: 12px;
                        overflow: hidden;
                        display: block;
                        overflow-x: auto;
                    }
                    th, td {
                        border: 1px solid #14FFFFFF;
                        padding: 10px;
                        text-align: left;
                    }
                    th {
                        background-color: #1E1E26;
                        font-weight: bold;
                    }
                    blockquote {
                        border-left: 4px solid #8B6CFF;
                        margin: 0;
                        padding-left: 16px;
                        color: #9494A0;
                    }
                    a {
                        color: #8B6CFF;
                        text-decoration: none;
                    }
                    img {
                        max-width: 100%;
                        border-radius: 12px;
                    }
                    ul, ol {
                        padding-left: 20px;
                    }
                    hr {
                        border: none;
                        border-top: 1px solid #14FFFFFF;
                        margin: 16px 0;
                    }
                </style>
                <script>
                    function updateContent(base64Md) {
                        try {
                            const md = decodeURIComponent(escape(window.atob(base64Md)));
                            document.getElementById('content').innerHTML = marked.parse(md);
                            
                            renderMathInElement(document.body, {
                                delimiters: [
                                  {left: '$$', right: '$$', display: true},
                                  {left: '\\[', right: '\\]', display: true},
                                  {left: '$', right: '$', display: false},
                                  {left: '\\(', right: '\\)', display: false}
                                ],
                                throwOnError: false
                            });
                        } catch (e) {
                            console.error(e);
                        }
                    }
                </script>
            </head>
            <body>
                <div id="content"></div>
            </body>
            </html>
        """.trimIndent()
        
        webView.loadDataWithBaseURL("https://localhost", html, "text/html", "UTF-8", null)
    }

    fun setMarkdown(markdown: String) {
        if (!isReady) {
            pendingMarkdown = markdown
            return
        }
        
        // Convert the special prompt math delimiters to KaTeX compatible ones
        // The user prompt mentioned: ax^2 + bx + c = 0
        // Let's replace the common PUA chars some LLMs output:
        var processed = markdown
            .replace("", "\\(")
            .replace("", "\\)")
            .replace("", "\\[")
            .replace("", "\\]")
            
        // Also ensure standard \[ \] and \( \) are intact.
        
        val base64Md = Base64.encodeToString(processed.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        webView.evaluateJavascript("updateContent('$base64Md');", null)
    }
}
