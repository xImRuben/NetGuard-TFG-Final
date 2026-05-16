import sqlite3

def mostrar_dispositivos():
    # Conectamos a la base de datos
    conexion = sqlite3.connect("netguard.db")
    cursor = conexion.cursor()

    # Pedimos todos los dispositivos guardados
    cursor.execute("SELECT ip_actual, mac_address, alias_dispositivo, estado_bloqueo FROM Dispositivos")
    dispositivos = cursor.fetchall()

    print("\n" + "="*75)
    print(" 🛡️  PANEL DE CONTROL DE DISPOSITIVOS - NETGUARD DB  🛡️")
    print("="*75)
    print(f"{'IP ACTUAL':<16} | {'MAC ADDRESS':<18} | {'ALIAS':<22} | {'BLOQUEADO'}")
    print("-" * 75)

    # Imprimimos cada dispositivo en una fila
    for dev in dispositivos:
        ip, mac, alias, bloqueado = dev
        # Convertimos el 0/1 de SQLite en algo visual
        estado_visual = "🔴 SÍ (Aislado)" if bloqueado else "🟢 NO (Permitido)"
        
        print(f"{ip:<16} | {mac:<18} | {alias:<22} | {estado_visual}")

    print("="*75 + "\n")
    conexion.close()

if __name__ == "__main__":
    mostrar_dispositivos()