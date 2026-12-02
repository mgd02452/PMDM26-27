package com.example.conectividad

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsInboxList(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val inbox = remember { SmsInbox(context) }
    // RETO 6: nos suscribimos al flujo; al entrar un SMS, la lista se redibuja sola
    val messages by inbox.messages.collectAsState(initial = emptyList())
    var filter by remember { mutableStateOf("") }
    val format = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    // RETO 6: filtro por número (los guardamos del más reciente al más antiguo)
    val shown = messages.filter { it.sender.contains(filter.trim()) }

    Column(modifier) {
        OutlinedTextField(
            value = filter, onValueChange = { filter = it },
            label = { Text("Filtrar por número") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        if (shown.isEmpty()) {
            Text(
                if (messages.isEmpty()) "Buzón vacío" else "Ningún SMS de ese número",
                modifier = Modifier.padding(top = 12.dp)
            )
        } else {
            LazyColumn {
                items(shown) { sms ->
                    ListItem(
                        overlineContent = { Text(format.format(Date(sms.timestamp))) }, // fecha
                        headlineContent = { Text(sms.sender) },                          // emisor
                        supportingContent = { Text(sms.body) }                           // cuerpo
                    )
                }
            }
        }
    }
}