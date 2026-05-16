package com.example.netguardmobile

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// --- FUNCIÓN NATIVA PARA LANZAR NOTIFICACIONES ---
fun mostrarNotificacion(context: Context, titulo: String, mensaje: String) {
    val canalId = "netguard_alertas"
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val canal = NotificationChannel(canalId, "Alertas de Intrusos", NotificationManager.IMPORTANCE_HIGH)
        notificationManager.createNotificationChannel(canal)
    }

    val builder = NotificationCompat.Builder(context, canalId)
        .setSmallIcon(android.R.drawable.ic_dialog_alert) // Icono de alerta nativo de Android
        .setContentTitle(titulo)
        .setContentText(mensaje)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)

    notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
}

// --- VIEWMODEL ---
class NetGuardViewModel : ViewModel() {
    var estaLogueado by mutableStateOf(false)
        private set
    var errorLogin by mutableStateOf("")
        private set
    var estaEscaneando by mutableStateOf(false)
        private set
    var dispositivos by mutableStateOf<List<Dispositivo>>(emptyList())
        private set
    var sostenibilidad by mutableStateOf<SostenibilidadData?>(null)
        private set

    fun intentarLogin(usuario: String, pass: String) {
        viewModelScope.launch {
            try {
                val respuesta = RetrofitClient.apiService.login(LoginRequest(usuario, pass))
                if (respuesta.success) {
                    estaLogueado = true
                    errorLogin = ""
                    cargarDatos()
                }
            } catch (e: Exception) { errorLogin = "⚠️ Credenciales incorrectas" }
        }
    }

    fun cargarDatos() {
        viewModelScope.launch {
            try {
                dispositivos = RetrofitClient.apiService.getDispositivos()
                sostenibilidad = RetrofitClient.apiService.getSostenibilidad()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun forzarEscaneo() {
        viewModelScope.launch {
            estaEscaneando = true
            try {
                RetrofitClient.apiService.escanearRed()
                cargarDatos()
            } catch (e: Exception) { e.printStackTrace() }
            finally { estaEscaneando = false }
        }
    }

    fun cambiarEstado(mac: String, bloquear: Boolean) {
        viewModelScope.launch {
            try {
                if (bloquear) RetrofitClient.apiService.bloquearDispositivo(mac)
                else RetrofitClient.apiService.desbloquearDispositivo(mac)
                cargarDatos()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun guardarHorario(mac: String, inicio: String, fin: String) {
        viewModelScope.launch {
            try {
                RetrofitClient.apiService.configurarHorario(mac, HorarioRequest(inicio, fin))
                cargarDatos()
            } catch (e: Exception) { e.printStackTrace() }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val viewModel: NetGuardViewModel = viewModel()
                    Crossfade(targetState = viewModel.estaLogueado, label = "LoginTransition") { logueado ->
                        if (logueado) PantallaDispositivos(viewModel) else PantallaLogin(viewModel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaLogin(viewModel: NetGuardViewModel) {
    var usuario by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF3E5F5)).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(8.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🛡️ NetGuard", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A148C))
                Text("Acceso de Administrador", fontSize = 14.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 24.dp))
                OutlinedTextField(value = usuario, onValueChange = { usuario = it }, label = { Text("Usuario") }, leadingIcon = { Icon(Icons.Default.Person, "User") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, leadingIcon = { Icon(Icons.Default.Lock, "Pass") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (viewModel.errorLogin.isNotEmpty()) { Text(viewModel.errorLogin, color = Color.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = { viewModel.intentarLogin(usuario, password) }, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A148C))) { Text("Entrar al Panel", fontSize = 16.sp) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaDispositivos(viewModel: NetGuardViewModel) {
    var tabSeleccionada by remember { mutableStateOf(0) }
    val categorias = listOf("Todos", "Móviles", "PC", "Bloqueados")
    val context = LocalContext.current

    // 1. Pedir permisos para notificaciones en Android 13+
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(Unit) { permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    }

    // 2. EL RADAR DE INTRUSOS: Se ejecuta cada 10 segundos buscando en el servidor
    LaunchedEffect(Unit) {
        while (true) {
            delay(10000) // Espera 10 segundos
            try {
                val alertas = RetrofitClient.apiService.getAlertas()
                alertas.forEach { alerta ->
                    // Si hay un intruso, hacemos sonar el móvil
                    mostrarNotificacion(
                        context = context,
                        titulo = "⚠️ Alerta de Intruso",
                        mensaje = "Dispositivo desconocido detectado (IP: ${alerta.ip_actual})"
                    )
                }
                if (alertas.isNotEmpty()) {
                    viewModel.cargarDatos() // Refresca la lista de la pantalla para ver al nuevo
                }
            } catch (e: Exception) { /* Si no hay conexión, ignoramos y volvemos a intentar luego */ }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("🛡️ NetGuard", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF3E5F5), titleContentColor = Color(0xFF4A148C)),
                    actions = {
                        IconButton(onClick = { viewModel.forzarEscaneo() }, enabled = !viewModel.estaEscaneando) {
                            if (viewModel.estaEscaneando) CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color(0xFF4A148C), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Refresh, contentDescription = "Escanear Red", tint = Color(0xFF4A148C))
                        }
                    }
                )
                ScrollableTabRow(selectedTabIndex = tabSeleccionada, containerColor = Color(0xFFF3E5F5), contentColor = Color(0xFF4A148C), edgePadding = 8.dp, indicator = { tabPositions -> TabRowDefaults.Indicator(Modifier.tabIndicatorOffset(tabPositions[tabSeleccionada]), color = Color(0xFF4A148C)) }) {
                    categorias.forEachIndexed { index, titulo ->
                        Tab(selected = tabSeleccionada == index, onClick = { tabSeleccionada = index }, text = { Text(titulo, fontWeight = if (tabSeleccionada == index) FontWeight.Bold else FontWeight.Normal) })
                    }
                }
            }
        },
        bottomBar = { viewModel.sostenibilidad?.let { PanelSostenibilidad(it) } }
    ) { padding ->
        val dispositivosFiltrados = viewModel.dispositivos.filter { dev ->
            val icono = obtenerIcono(dev.fabricante, dev.ip_actual)
            when (tabSeleccionada) {
                1 -> icono == "📱"
                2 -> icono == "💻"
                3 -> dev.estado_bloqueo == 1
                else -> true
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(dispositivosFiltrados) { dispositivo -> TarjetaDispositivo(dispositivo, viewModel) }
        }
    }
}

fun obtenerIcono(fabricante: String?, ip: String): String {
    if (fabricante == null) return "🔌"
    val f = fabricante.lowercase()
    if (ip == "192.168.1.1" || f.contains("arcadyan") || f.contains("tp-link")) return "🌐"
    if (f.contains("apple") || f.contains("samsung") || f.contains("xiaomi")) return "📱"
    if (f.contains("giga-byte") || f.contains("intel") || f.contains("hp")) return "💻"
    if (f.contains("lg") || f.contains("sony")) return "📺"
    return "🔌"
}

@Composable
fun TarjetaDispositivo(dispositivo: Dispositivo, viewModel: NetGuardViewModel) {
    val estaBloqueado = dispositivo.estado_bloqueo == 1
    val icono = obtenerIcono(dispositivo.fabricante, dispositivo.ip_actual)
    var mostrarDialogo by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp),
        colors = CardDefaults.cardColors(containerColor = if (estaBloqueado) Color(0xFFFFEBEE) else Color.White)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(50.dp).background(Color(0xFFF5F5F5), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text(text = icono, fontSize = 24.sp) }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = dispositivo.alias_dispositivo, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(text = "IP: ${dispositivo.ip_actual}", fontSize = 11.sp, color = Color.Gray)
                val estadoTexto = if (estaBloqueado) "🔴 Bloqueado" else "🟢 En Línea"
                val estadoColor = if (estaBloqueado) Color(0xFFD32F2F) else Color(0xFF388E3C)
                Text(text = estadoTexto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = estadoColor, modifier = Modifier.padding(top = 4.dp))
            }
            IconButton(onClick = { mostrarDialogo = true }) { Text("⏰", fontSize = 20.sp) }
            Switch(
                checked = !estaBloqueado, onCheckedChange = { isChecked -> viewModel.cambiarEstado(dispositivo.mac_address, !isChecked) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF4CAF50), checkedTrackColor = Color(0xFFA5D6A7), uncheckedThumbColor = Color(0xFFF44336), uncheckedTrackColor = Color(0xFFEF9A9A))
            )
        }
    }

    if (mostrarDialogo) {
        var horaInicio by remember { mutableStateOf(dispositivo.hora_inicio?.takeIf { it.isNotEmpty() } ?: "23:00") }
        var horaFin by remember { mutableStateOf(dispositivo.hora_fin?.takeIf { it.isNotEmpty() } ?: "07:00") }

        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text(text = "⏰ Programar Toque de Queda", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Introduce la hora en formato HH:MM.", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 16.dp))
                    OutlinedTextField(value = horaInicio, onValueChange = { horaInicio = it }, label = { Text("Hora de Inicio (Corte)") }, singleLine = true)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = horaFin, onValueChange = { horaFin = it }, label = { Text("Hora de Fin (Reconexión)") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { viewModel.guardarHorario(dispositivo.mac_address, horaInicio, horaFin); mostrarDialogo = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A148C))) { Text("Guardar", color = Color.White) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.guardarHorario(dispositivo.mac_address, "", ""); mostrarDialogo = false }) { Text("Eliminar Horario", color = Color.Red) }
                    TextButton(onClick = { mostrarDialogo = false }) { Text("Cancelar", color = Color.Gray) }
                }
            }
        )
    }
}

@Composable
fun PanelSostenibilidad(datos: SostenibilidadData) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)), elevation = CardDefaults.cardElevation(8.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("⚡ Consumo Activo", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold); Text("${datos.consumo_w} W", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32)) }
                Column(horizontalAlignment = Alignment.End) { Text("🌱 Ahorro CO2", fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold); Text("${datos.ahorro_co2} kg", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32)) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("💡 ${datos.consejo}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF558B2F))
        }
    }
}