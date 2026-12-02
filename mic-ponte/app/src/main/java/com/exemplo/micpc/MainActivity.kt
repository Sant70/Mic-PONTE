package com.exemplo.micpc

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var transmitindo = false
    private lateinit var campoIp: EditText
    private lateinit var botaoIniciar: Button
    private lateinit var botaoMudo: Button
    private lateinit var status: TextView

    private val pedirPermissoes =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { resultado ->
            if (resultado[Manifest.permission.RECORD_AUDIO] == true) iniciarServico()
            else Toast.makeText(this, "Permissão de microfone negada", Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        campoIp = findViewById(R.id.campoIp)
        botaoIniciar = findViewById(R.id.botaoIniciar)
        botaoMudo = findViewById(R.id.botaoMudo)
        status = findViewById(R.id.status)

        TransmissaoService.mutado = true
        atualizarBotaoMudo()

        botaoIniciar.setOnClickListener {
            if (transmitindo) pararServico()
            else pedirPermissoesEIniciar()
        }

        botaoMudo.setOnClickListener {
            TransmissaoService.mutado = !TransmissaoService.mutado
            atualizarBotaoMudo()
            startService(
                Intent(this, TransmissaoService::class.java)
                    .setAction(TransmissaoService.ACAO_MUDO)
                    .putExtra(TransmissaoService.EXTRA_MUTADO, TransmissaoService.mutado)
            )
        }
    }

    private fun pedirPermissoesEIniciar() {
        val permissoes = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissoes.add(Manifest.permission.POST_NOTIFICATIONS)
        pedirPermissoes.launch(permissoes.toTypedArray())
    }

    private fun iniciarServico() {
        val ip = campoIp.text.toString().trim()
        if (ip.isEmpty()) {
            Toast.makeText(this, "Digite o IP do PC", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, TransmissaoService::class.java)
            .setAction(TransmissaoService.ACAO_INICIAR)
            .putExtra(TransmissaoService.EXTRA_IP, ip)
        ContextCompat.startForegroundService(this, intent)
        transmitindo = true
        botaoIniciar.text = "Parar"
        status.text = "Conectado a $ip"
    }

    private fun pararServico() {
        startService(Intent(this, TransmissaoService::class.java).setAction(TransmissaoService.ACAO_PARAR))
        transmitindo = false
        botaoIniciar.text = "Iniciar"
        status.text = "Parado"
    }

    private fun atualizarBotaoMudo() {
        if (TransmissaoService.mutado) {
            botaoMudo.text = "MUTADO"
            botaoMudo.setBackgroundColor(Color.RED)
        } else {
            botaoMudo.text = "DESMUTADO"
            botaoMudo.setBackgroundColor(Color.GREEN)
        }
    }
}
