package com.example.netguardmobile

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Body

data class Dispositivo(
    val mac_address: String,
    val ip_actual: String,
    val fabricante: String?,
    val alias_dispositivo: String,
    val tipo_conexion: String?,
    val estado_bloqueo: Int,
    val hora_inicio: String? = "",
    val hora_fin: String? = ""
)

// NUEVO: Molde para las alertas
data class Alerta(
    val mac_address: String,
    val ip_actual: String,
    val fabricante: String?
)

data class SostenibilidadData(val consumo_w: Double, val ahorro_co2: Double, val consejo: String)
data class LoginRequest(val username: String, val password: String)
data class LoginResponse(val success: Boolean, val token: String)
data class HorarioRequest(val hora_inicio: String, val hora_fin: String)

interface ApiService {
    @POST("api/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @GET("api/dispositivos")
    suspend fun getDispositivos(): List<Dispositivo>

    @GET("api/sostenibilidad")
    suspend fun getSostenibilidad(): SostenibilidadData

    @POST("api/dispositivos/{mac}/bloquear")
    suspend fun bloquearDispositivo(@Path("mac") mac: String)

    @POST("api/dispositivos/{mac}/desbloquear")
    suspend fun desbloquearDispositivo(@Path("mac") mac: String)

    @POST("api/red/escanear")
    suspend fun escanearRed()

    @POST("api/dispositivos/{mac}/horario")
    suspend fun configurarHorario(@Path("mac") mac: String, @Body request: HorarioRequest)

    // NUEVA RUTA: Preguntar por intrusos
    @GET("api/alertas")
    suspend fun getAlertas(): List<Alerta>
}

object RetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:8000/"
    val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}