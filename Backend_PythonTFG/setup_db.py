import sqlite3
import os

def inicializar_base_datos():
    print("[*] Iniciando la creación de la base de datos NetGuard...")
    
    # Esto crea el archivo netguard.db en tu carpeta (o se conecta si ya existe)
    conexion = sqlite3.connect("netguard.db")
    cursor = conexion.cursor()

    # 1. Tabla Usuarios
    cursor.execute('''
    CREATE TABLE IF NOT EXISTS Usuarios (
        id_usuario INTEGER PRIMARY KEY AUTOINCREMENT,
        nombre TEXT NOT NULL,
        email TEXT UNIQUE NOT NULL,
        password_hash TEXT NOT NULL,
        rol TEXT NOT NULL
    )
    ''')
    print("[-] Tabla 'Usuarios' verificada/creada.")

    # 2. Tabla Dispositivos (El núcleo del escáner y los bloqueos)
    cursor.execute('''
    CREATE TABLE IF NOT EXISTS Dispositivos (
        mac_address TEXT PRIMARY KEY,
        ip_actual TEXT NOT NULL,
        fabricante TEXT,
        alias_dispositivo TEXT,
        tipo_conexion TEXT,
        estado_bloqueo BOOLEAN DEFAULT 0
    )
    ''')
    print("[-] Tabla 'Dispositivos' verificada/creada.")

    # 3. Tabla Registro de Auditoría (Logs de conexiones)
    cursor.execute('''
    CREATE TABLE IF NOT EXISTS Registro_Auditoria (
        id_log INTEGER PRIMARY KEY AUTOINCREMENT,
        mac_address TEXT NOT NULL,
        tipo_evento TEXT NOT NULL,
        fecha_hora DATETIME DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (mac_address) REFERENCES Dispositivos (mac_address)
    )
    ''')
    print("[-] Tabla 'Registro_Auditoria' verificada/creada.")

    # 4. Tabla Métricas de Sostenibilidad (Green IT)
    cursor.execute('''
    CREATE TABLE IF NOT EXISTS Metricas_Sostenibilidad (
        id_metrica INTEGER PRIMARY KEY AUTOINCREMENT,
        mac_address TEXT NOT NULL,
        consumo_estimado_vatios REAL NOT NULL,
        fecha_medicion DATE DEFAULT CURRENT_DATE,
        FOREIGN KEY (mac_address) REFERENCES Dispositivos (mac_address)
    )
    ''')
    print("[-] Tabla 'Metricas_Sostenibilidad' verificada/creada.")

    # Guardamos los cambios y cerramos la conexión
    conexion.commit()
    conexion.close()
    print("[+] ¡Base de datos creada con éxito! Archivo 'netguard.db' generado.")

if __name__ == "__main__":
    inicializar_base_datos()