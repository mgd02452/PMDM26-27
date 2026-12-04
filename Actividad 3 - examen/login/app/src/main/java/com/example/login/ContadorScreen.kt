package com.example.login

import android.R.attr.text
import android.util.Patterns
import android.widget.Button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.room.util.TableInfo


@Composable
fun ContadorScreen() {
    var contador by rememberSaveable { mutableStateOf(0) }
    var url by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf(0) }

    val isError = !Patterns.WEB_URL.matcher(url).matches()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {count--}) {text(stringResource(R.string.decrementar_contador))}
            Text(text = count.toString(), fontSize = 32)
            Button(onClick = {count++}) {text(stringResource(R.string.incrementar_Contador))}
        }
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label ={Text(stringResource(R.string.url_label))} ,
            isError = isError,
            suporting = {if (isError) Text(stringResource(R.string.url_error))},
            singleLine = true,
            modifier = Modifier.fillMaxSize()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {length = url.length}) {
            Text(stringResource(R.string.longitud_url))
        }
    }
}

