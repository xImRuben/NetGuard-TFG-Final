import scapy.all as scapy
import sqlite3
import requests
import time

def obtener_fabricante(mac):
    """Consulta una API pública para traducir la MAC al nombre del fabricante."""
    try:
        # Usamos macvendors.com para traducir la dirección física
        url = f"https://api.macvendors.com/{mac}"
        respuesta = requests.get(url)
        if respuesta.status_code == 200:
            return respuesta.text
        return "Desconocido"
    except:
        return "Desconocido"

def guardar_dispositivo(ip, mac, fabricante):
    """Guarda el dispositivo actualizando su IP y su Fabricante real."""
    conexion = sqlite3.connect("netguard.db")
    cursor = conexion.cursor()
    
    # Ahora guardamos también el fabricante y un alias más amigable
    alias_inteligente = f"Dispositivo {fabricante}" if fabricante != "Desconocido" else "Dispositivo Desconocido"
    
    cursor.execute('''
        INSERT INTO Dispositivos (mac_address, ip_actual, fabricante, alias_dispositivo)
        VALUES (?, ?, ?, ?)
        ON CONFLICT(mac_address) DO UPDATE SET 
            ip_actual=excluded.ip_actual,
            fabricante=excluded.fabricante,
            alias_dispositivo=excluded.alias_dispositivo
    ''', (mac, ip, fabricante, alias_inteligente))
    
    cursor.execute('''
        INSERT INTO Registro_Auditoria (mac_address, tipo_evento)
        VALUES (?, ?)
    ''', (mac, "DETECTADO_EN_RED"))
    
    conexion.commit()
    conexion.close()

def escanear_red(ip_rango):
    print(f"[*] Escaneando red: {ip_rango} y consultando fabricantes a nivel mundial...")
    
    arp_request = scapy.ARP(pdst=ip_rango)
    broadcast = scapy.Ether(dst="ff:ff:ff:ff:ff:ff")
    arp_request_broadcast = broadcast/arp_request
    
    respuestas_recibidas = scapy.srp(arp_request_broadcast, timeout=2, verbose=False)[0]
    
    print("\n---------------------------------------------------")
    print(" 🔍 Sincronización y Traducción de Fabricantes 🔍")
    print("---------------------------------------------------")
    
    for enviada, recibida in respuestas_recibidas:
        ip = recibida.psrc
        mac = recibida.hwsrc
        
        # 1. Preguntamos a internet quién fabricó esta tarjeta de red
        fabricante = obtener_fabricante(mac)
        
        # 2. Lo guardamos en la base de datos
        guardar_dispositivo(ip, mac, fabricante)
        
        print(f"[+] IP: {ip:<15} | MAC: {mac} | Fabricante: {fabricante}")
        
        # Pausa de 1 segundo obligatoria por las reglas de la API gratuita
        time.sleep(1)

if __name__ == "__main__":
    rango_red_local = "192.168.1.1/24" 
    escanear_red(rango_red_local)
    print("\n[!] Escaneo finalizado. Base de datos enriquecida con datos reales.")