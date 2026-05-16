from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from contextlib import asynccontextmanager
import sqlite3
import hashlib
import subprocess
import asyncio
from datetime import datetime

# --- CONFIGURACIÓN DE BASE DE DATOS ---
def get_db_connection():
    conn = sqlite3.connect("netguard.db")
    conn.row_factory = sqlite3.Row
    return conn

def init_db():
    conn = get_db_connection()
    conn.execute('DROP TABLE IF EXISTS Usuarios')
    conn.execute('''
        CREATE TABLE Usuarios (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE,
            password_hash TEXT
        )
    ''')
    admin = conn.execute("SELECT * FROM Usuarios WHERE username = 'admin'").fetchone()
    if not admin:
        pwd_hash = hashlib.sha256("admin".encode()).hexdigest()
        conn.execute("INSERT INTO Usuarios (username, password_hash) VALUES (?, ?)", ("admin", pwd_hash))
    
    try:
        conn.execute("ALTER TABLE Dispositivos ADD COLUMN hora_inicio TEXT DEFAULT ''")
        conn.execute("ALTER TABLE Dispositivos ADD COLUMN hora_fin TEXT DEFAULT ''")
    except sqlite3.OperationalError:
        pass 
        
    # NUEVO: Columna para saber si ya hemos enviado una notificación al móvil
    try:
        conn.execute("ALTER TABLE Dispositivos ADD COLUMN notificado INTEGER DEFAULT 0")
    except sqlite3.OperationalError:
        pass # Si ya existe, no pasa nada

    conn.commit()
    conn.close()

# --- TAREA EN SEGUNDO PLANO (EL RELOJ VIGILANTE) ---
async def vigilante_horarios():
    while True:
        ahora = datetime.now().strftime("%H:%M")
        conn = get_db_connection()
        try:
            dispositivos = conn.execute("SELECT mac_address, hora_inicio, hora_fin, estado_bloqueo FROM Dispositivos WHERE hora_inicio != '' AND hora_fin != ''").fetchall()
            for dev in dispositivos:
                mac = dev["mac_address"]
                inicio = dev["hora_inicio"]
                fin = dev["hora_fin"]
                estado_actual = dev["estado_bloqueo"]

                debe_estar_bloqueado = False
                if inicio < fin:
                    debe_estar_bloqueado = inicio <= ahora < fin
                else: 
                    debe_estar_bloqueado = ahora >= inicio or ahora < fin

                if debe_estar_bloqueado and estado_actual == 0:
                    conn.execute("UPDATE Dispositivos SET estado_bloqueo = 1 WHERE mac_address = ?", (mac,))
                    conn.commit()
                    print(f"[*] ⏰ TOQUE DE QUEDA: Dispositivo {mac} bloqueado automáticamente a las {ahora}.")
                
                elif not debe_estar_bloqueado and estado_actual == 1:
                    conn.execute("UPDATE Dispositivos SET estado_bloqueo = 0 WHERE mac_address = ?", (mac,))
                    conn.commit()
                    print(f"[*] ⏰ FIN TOQUE DE QUEDA: Dispositivo {mac} restaurado a las {ahora}.")
        except Exception as e:
            print(f"Error en el vigilante: {e}")
        finally:
            conn.close()
        
        await asyncio.sleep(60)

# --- CICLO DE VIDA DE LA API ---
@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    task = asyncio.create_task(vigilante_horarios())
    yield
    task.cancel()

app = FastAPI(title="NetGuard API REST", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# --- MODELOS DE DATOS ---
class LoginRequest(BaseModel):
    username: str
    password: str

class HorarioRequest(BaseModel):
    hora_inicio: str
    hora_fin: str

# --- ENDPOINTS REST ---
@app.post("/api/login")
def login(req: LoginRequest):
    conn = get_db_connection()
    user = conn.execute("SELECT * FROM Usuarios WHERE username = ?", (req.username,)).fetchone()
    conn.close()
    if user:
        pwd_hash = hashlib.sha256(req.password.encode()).hexdigest()
        if pwd_hash == user["password_hash"]:
            return {"success": True, "token": "netguard-token-valido"}
    raise HTTPException(status_code=401, detail="Credenciales incorrectas")

@app.get("/api/dispositivos")
def obtener_dispositivos():
    conn = get_db_connection()
    dispositivos = conn.execute("SELECT * FROM Dispositivos").fetchall()
    conn.close()
    return [dict(dispositivo) for dispositivo in dispositivos]

@app.post("/api/dispositivos/{mac}/bloquear")
def bloquear_dispositivo(mac: str):
    conn = get_db_connection()
    conn.execute("UPDATE Dispositivos SET estado_bloqueo = 1 WHERE mac_address = ?", (mac,))
    conn.commit()
    conn.close()
    return {"mensaje": f"Dispositivo bloqueado."}

@app.post("/api/dispositivos/{mac}/desbloquear")
def desbloquear_dispositivo(mac: str):
    conn = get_db_connection()
    conn.execute("UPDATE Dispositivos SET estado_bloqueo = 0 WHERE mac_address = ?", (mac,))
    conn.commit()
    conn.close()
    return {"mensaje": f"Dispositivo desbloqueado."}

@app.post("/api/dispositivos/{mac}/horario")
def configurar_horario(mac: str, req: HorarioRequest):
    conn = get_db_connection()
    conn.execute("UPDATE Dispositivos SET hora_inicio = ?, hora_fin = ? WHERE mac_address = ?", (req.hora_inicio, req.hora_fin, mac))
    conn.commit()
    conn.close()
    return {"mensaje": f"Horario guardado."}

@app.post("/api/red/escanear")
def forzar_escaneo_red():
    try:
        subprocess.run(["python", "escaner_db.py"], check=True)
        return {"success": True, "mensaje": "Escaneo completado"}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

# NUEVO: RUTA PARA LAS ALERTAS (El móvil preguntará aquí)
@app.get("/api/alertas")
def comprobar_alertas():
    conn = get_db_connection()
    # Buscamos si hay algún dispositivo que no haya sido notificado (notificado = 0)
    nuevos = conn.execute("SELECT mac_address, ip_actual, fabricante FROM Dispositivos WHERE notificado = 0").fetchall()
    
    alertas = []
    for dev in nuevos:
        alertas.append(dict(dev))
        # Marcamos como notificado (1) para que no vuelva a saltar la alerta
        conn.execute("UPDATE Dispositivos SET notificado = 1 WHERE mac_address = ?", (dev["mac_address"],))
    
    conn.commit()
    conn.close()
    return alertas

@app.get("/api/sostenibilidad")
def calcular_sostenibilidad():
    conn = get_db_connection()
    dispositivos = conn.execute("SELECT fabricante, estado_bloqueo, alias_dispositivo FROM Dispositivos").fetchall()
    conn.close()
    consumo_activo_w = 0
    ahorro_w = 0
    consejo = "No hay recomendaciones activas"
    max_consumo_w = 0
    max_consumo_dev = ""

    for dev in dispositivos:
        fab = (dev["fabricante"] or "").lower()
        vatios = 10 
        if "arcadyan" in fab or "tp-link" in fab: vatios = 15
        elif "apple" in fab or "samsung" in fab or "xiaomi" in fab: vatios = 5
        elif "giga-byte" in fab or "intel" in fab or "hp" in fab: vatios = 65
        elif "lg" in fab or "sony" in fab: vatios = 85

        if dev["estado_bloqueo"] == 0:
            consumo_activo_w += vatios
            if vatios > max_consumo_w and vatios > 15: 
                max_consumo_w = vatios
                max_consumo_dev = dev["alias_dispositivo"]
        else: ahorro_w += vatios

    ahorro_co2 = (ahorro_w * 24 / 1000) * 0.25
    if max_consumo_dev: consejo = f"Bloquear/Apagar {max_consumo_dev} (Ahorras {max_consumo_w}W)"
    else: consejo = "¡Consumo optimizado al máximo! 🌱"
    
    return {"consumo_w": round(consumo_activo_w, 1), "ahorro_co2": round(ahorro_co2, 2), "consejo": consejo}