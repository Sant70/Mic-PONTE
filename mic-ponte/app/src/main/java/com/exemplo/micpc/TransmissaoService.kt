package com.exemplo.micpc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import kotlin.concurrent.thread

class TransmissaoService : Service() {

    companion object {
        const val ACAO_INICIAR = "iniciar"
        const val ACAO_PARAR = "parar"
        const val ACAO_MUDO = "mudo"
        const val EXTRA_IP = "ip"
        const val EXTRA_MUTADO = "mutado"
        const val CANAL_ID = "transmissao"
        const val NOTIFICACAO_ID = 1
        @Volatile var mutado = true
    }

    private val taxa = 16000
    private val porta = 5005
    private val quadro = 640 // 20 ms a 16 kHz, 16 bits, mono

    private var gravador: AudioRecord? = null
    private var socket: DatagramSocket? = null
    @Volatile private var ativo = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACAO_INICIAR -> iniciar(intent.getStringExtra(EXTRA_IP) ?: "")
            ACAO_MUDO -> mutado = intent.getBooleanExtra(EXTRA_MUTADO, true)
            ACAO_PARAR -> pararTudo()
        }
        return START_NOT_STICKY
    }

    private fun iniciar(ip: String) {
        if (ativo) return

        val endereco = try {
            InetAddress.getByName(ip)
        } catch (e: Exception) {
            pararTudo()
            return
        }

        criarCanal()
        startForeground(
            NOTIFICACAO_ID,
            notificacao(),
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        )

        val tamanhoMin = AudioRecord.getMinBufferSize(taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val gravadorNovo = AudioRecord(
            MediaRecorder.AudioSource.MIC, taxa,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, tamanhoMin * 2
        )
        val socketNovo = DatagramSocket()
        gravador = gravadorNovo
        socket = socketNovo
        ativo = true
        gravadorNovo.startRecording()

        thread(name = "captura") {
            val buffer = ByteArray(quadro)
            val cabecalho = ByteBuffer.allocate(4)
            var sequencia = 0
            while (ativo) {
                val lidos = gravadorNovo.read(buffer, 0, quadro)
                if (lidos <= 0 || mutado) continue
                cabecalho.clear()
                cabecalho.putInt(sequencia++)
                val pacote = cabecalho.array() + buffer.copyOf(lidos)
                try {
                    socketNovo.send(DatagramPacket(pacote, pacote.size, endereco, porta))
                } catch (e: Exception) {
                    // socket fechado durante a parada
                }
            }
        }
    }

    private fun pararTudo() {
        ativo = false
        gravador?.let {
            try { it.stop() } catch (_: Exception) {}
            it.release()
        }
        socket?.close()
        gravador = null
        socket = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        pararTudo()
        super.onDestroy()
    }

    private fun criarCanal() {
        val canal = NotificationChannel(CANAL_ID, "Transmissão do microfone", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    private fun notificacao(): Notification =
        NotificationCompat.Builder(this, CANAL_ID)
            .setContentTitle("Mic Ponte")
            .setContentText(if (mutado) "Mutado" else "Transmitindo")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
}
