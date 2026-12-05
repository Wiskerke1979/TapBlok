package com.cj.tapblok

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Intent
import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cj.tapblok.ui.theme.TapBlokTheme
import java.io.IOException

class NfcWriteActivity : ComponentActivity() {

    companion object {
        const val NFC_MIME_TYPE = "application/vnd.com.cj.tapblok"
    }

    private var nfcAdapter: NfcAdapter? = null
    private var ndefMessage: NdefMessage? = null
    private var selectedAction: NfcTagAction? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (nfcAdapter == null) {
            Toast.makeText(this, "NFC is not available on this device.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val savedAction = savedInstanceState?.getString("nfc_action")
        if (savedAction != null) {
            selectAction(NfcTagAction.valueOf(savedAction))
        } else {
            val actions = NfcTagAction.entries
            AlertDialog.Builder(this)
                .setTitle("Choose a tag action")
                .setItems(actions.map { it.label }.toTypedArray()) { _, index ->
                    selectAction(actions[index])
                }
                .setOnCancelListener { finish() }
                .show()
        }
    }

    private fun selectAction(action: NfcTagAction) {
        selectedAction = action
        ndefMessage = createNdefMessage(action.payload(this))

        setContent {
            TapBlokTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(32.dp))
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Hold your NFC tag against the back of your phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("nfc_action", selectedAction?.name)
    }

    override fun onResume() {
        super.onResume()
        // Enable foreground dispatch to give this activity priority for NFC intents
        val intent = Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_MUTABLE)
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent, null, null)
    }

    override fun onPause() {
        super.onPause()
        // Disable foreground dispatch when the activity is not in the foreground
        nfcAdapter?.disableForegroundDispatch(this)
    }

    // This method is called when an NFC tag is detected while the activity is in the foreground
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tag: Tag? = intent.getParcelableExtraCompat<Tag>(NfcAdapter.EXTRA_TAG)
        val message = ndefMessage ?: return
        if (tag != null && writeNdefMessageToTag(message, tag)) {
            finish()
        }
    }

    private fun createNdefMessage(payload: String): NdefMessage {
        val mimeType = NFC_MIME_TYPE
        val mimeRecord = NdefRecord.createMime(mimeType, payload.toByteArray(Charsets.UTF_8))
        return NdefMessage(arrayOf(mimeRecord))
    }

    private fun writeNdefMessageToTag(message: NdefMessage, tag: Tag): Boolean {
        try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.use {
                    it.connect()
                    if (!it.isWritable || it.maxSize < message.toByteArray().size) {
                        Toast.makeText(this, "Tag is read-only or too small.", Toast.LENGTH_SHORT).show()
                        return false
                    }
                    it.writeNdefMessage(message)
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                if (formatable == null) {
                    Toast.makeText(this, "This tag cannot be written.", Toast.LENGTH_SHORT).show()
                    return false
                }
                formatable.use {
                    it.connect()
                    it.format(message)
                }
            }
        } catch (e: IOException) {
            Log.e("NfcWriteActivity", "Error writing NFC tag", e)
            Toast.makeText(this, "Failed to write tag. Try scanning again.", Toast.LENGTH_SHORT).show()
            return false
        } catch (e: FormatException) {
            Log.e("NfcWriteActivity", "Invalid NFC tag format", e)
            Toast.makeText(this, "Failed to format tag.", Toast.LENGTH_SHORT).show()
            return false
        }
        Toast.makeText(this, "Tag written successfully!", Toast.LENGTH_SHORT).show()
        return true
    }
}
