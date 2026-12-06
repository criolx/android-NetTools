package com.criolx.nettools

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.widget.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

class MainActivity : Activity() {

    private lateinit var inputTarget: EditText
    private lateinit var txtOutput: TextView
    private lateinit var scrollView: ScrollView
    private var isRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bgDark = Color.parseColor("#0D1117")
        val bgConsole = Color.parseColor("#161B22")
        val accentBlue = Color.parseColor("#58A6FF")
        val terminalGreen = Color.parseColor("#3FB950")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgDark)
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "android-nettools v1.0 [API 19+]"
            setTextColor(accentBlue)
            textSize = 18f
            typeface = Typeface.MONOSPACE
        }
        val subtitle = TextView(this).apply {
            text = "https://github.com"
            setTextColor(Color.GRAY)
            textSize = 12f
            typeface = Typeface.MONOSPACE
        }
        root.addView(title)
        root.addView(subtitle)

        inputTarget = EditText(this).apply {
            setText("8.8.8.8")
            hint = "IP ou Dominio Alvo"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(bgConsole)
            setPadding(24, 24, 24, 24)
            typeface = Typeface.MONOSPACE
            isSingleLine = true
        }
        val inputParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 24, 0, 16) }
        root.addView(inputTarget, inputParams)

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(createButton("Minha Rede") {
            setConsole(getNetworkInfo())
        })
        row1.addView(createButton("Ping (4x)") {
            val host = inputTarget.text.toString().trim()
            runAsync("Executando ping em $host...\n\n") { runPing(host) }
        })
        root.addView(row1)

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(createButton("Port Scan") {
            val host = inputTarget.text.toString().trim()
            runAsync("Escaneando portas em $host...\n\n") { scanPorts(host) }
        })
        row2.addView(createButton("DNS Lookup") {
            val host = inputTarget.text.toString().trim()
            runAsync("Resolvendo DNS para $host...\n\n") { dnsLookup(host) }
        })
        root.addView(row2)

        scrollView = ScrollView(this).apply {
            setBackgroundColor(bgConsole)
            setPadding(24, 24, 24, 24)
        }
        txtOutput = TextView(this).apply {
            text = "Pronto. Selecione uma ferramenta acima.\n"
            setTextColor(terminalGreen)
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        scrollView.addView(txtOutput)

        val consoleParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ).apply { setMargins(0, 20, 0, 0) }
        root.addView(scrollView, consoleParams)

        setContentView(root)
    }

    private fun createButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#21262D"))
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 6, 6, 6)
            }
            setOnClickListener {
                if (!isRunning) onClick()
            }
        }
    }

    private fun setConsole(text: String) {
        runOnUiThread {
            txtOutput.text = text
            scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun runAsync(initialMsg: String, task: () -> String) {
        isRunning = true
        setConsole(initialMsg)
        Thread {
            val result = task()
            runOnUiThread {
                txtOutput.append(result)
                isRunning = false
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun getNetworkInfo(): String {
        val sb = StringBuilder("=== STATUS DA REDE ===\n\n")
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val info = cm.activeNetworkInfo
            if (info == null || !info.isConnected) {
                return "Status: Desconectado\n"
            }
            sb.append("Conexao: ${info.typeName} (${info.subtypeName})\n")

            if (info.type == ConnectivityManager.TYPE_WIFI) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val dhcp = wm.dhcpInfo
                sb.append("Gateway: ${Formatter.formatIpAddress(dhcp.gateway)}\n")
                sb.append("DNS 1:   ${Formatter.formatIpAddress(dhcp.dns1)}\n")
                sb.append("DNS 2:   ${Formatter.formatIpAddress(dhcp.dns2)}\n")
            }

            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(':') == false) {
                        sb.append("IP (${intf.name}): ${addr.hostAddress}\n")
                    }
                }
            }
        } catch (e: Exception) {
            sb.append("Erro: ${e.message}\n")
        }
        return sb.toString()
    }

    private fun runPing(host: String): String {
        return try {
            val process = ProcessBuilder("/system/bin/ping", "-c", "4", host)
                .redirectErrorStream(true)
                .start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val out = reader.readText()
            process.waitFor()
            if (out.isBlank()) "Sem resposta do host.\n" else out
        } catch (e: Exception) {
            "Erro ao executar ping: ${e.message}\n"
        }
    }

    private fun scanPorts(host: String): String {
        val ports = listOf(
            21 to "FTP", 22 to "SSH", 23 to "Telnet", 53 to "DNS",
            80 to "HTTP", 443 to "HTTPS", 445 to "SMB",
            3306 to "MySQL", 3389 to "RDP", 8080 to "HTTP-Alt"
        )
        val sb = StringBuilder()
        for ((port, service) in ports) {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(host, port), 400)
                socket.close()
                sb.append("[ABERTA]   Porta $port ($service)\n")
            } catch (_: Exception) {
                sb.append("[FECHADA]  Porta $port ($service)\n")
            }
        }
        return sb.toString()
    }

    private fun dnsLookup(domain: String): String {
        return try {
            val addresses = InetAddress.getAllByName(domain)
            val sb = StringBuilder("Registros para $domain:\n\n")
            for (addr in addresses) {
                sb.append("-> ${addr.hostAddress}\n")
            }
            sb.toString()
        } catch (e: Exception) {
            "Falha ao resolver DNS: ${e.message}\n"
        }
    }
}
