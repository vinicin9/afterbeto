
package com.vinicin9.afterbeto

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.net.Uri

import org.json.JSONArray
import org.json.JSONObject

import java.util.UUID

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*

import kotlinx.coroutines.launch

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(buildNovaHome(this))
    }
}

// ============================================================
// EXTENSÕES (SCRIPTS)
// ============================================================

// COLE AQUI O BLOCO COMPLETO QUE VOCÊ ENVIOU:
// Extension
// ExtensionStore
// normalizeType
// runScript
// ExtensionEditDialog
// ExtensionsScreen
