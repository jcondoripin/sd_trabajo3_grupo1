# 🎓 Guía Práctica: Envío de Archivos en P2P

## Configuración Rápida

### Requisitos
- ✅ Java 8 o superior instalado
- ✅ Maven instalado
- ✅ Proyecto compilado y empaquetado

---

## Demostración Paso a Paso

### 📍 Paso 1: Compilar (si no lo ha hecho)

```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"
mvn clean package
```

**Resultado esperado**: 
```
BUILD SUCCESS
Total time: X.XXX s
```

---

### 📍 Paso 2: Abrir 2 PowerShell/CMD

**IMPORTANTE**: Abra **2 terminales diferentes**

#### Terminal 1 (Peer1)
```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"
```

#### Terminal 2 (Peer2)
```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"
```

---

### 📍 Paso 3: Iniciar Peer1 (Terminal 1)

```powershell
java -jar -DpeerName=Peer1 target\p2p.jar -n Peer1 -b 50670
```

**Deberá ver**:
```
[INFO] Peer1 Successfully bind to 50670
```

> ⏸️ Deje esta terminal abierta y funcionando

---

### 📍 Paso 4: Iniciar Peer2 (Terminal 2)

```powershell
java -jar -DpeerName=Peer2 target\p2p.jar -n Peer2 -b 50671
```

**Deberá ver**:
```
[INFO] Peer2 Successfully bind to 50671
```

---

### 📍 Paso 5: Conectar los Peers (Terminal 1)

En **Terminal 1**, escriba:
```
connect localhost 50671
```

**Resultado en Terminal 1**:
```
[INFO] Successfully connected to localhost:50671
```

---

### 📍 Paso 6: Crear un archivo de prueba (Terminal 2)

En **Terminal 2**, abra PowerShell nuevamente (Terminal 3) en el mismo directorio:

```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"
```

Cree un archivo de prueba:

```powershell
# Opción 1: Crear archivo con texto
@"
Contenido de prueba
Este es un archivo para demostración
Fue enviado entre peers P2P
"@ | Out-File test.txt -Encoding UTF8

# Verificar que se creó
Get-Content test.txt
```

**Salida esperada**:
```
Contenido de prueba
Este es un archivo para demostración
Fue enviado entre peers P2P
```

---

### 📍 Paso 7: Enviar el archivo (Terminal 2)

En **Terminal 2** (donde está corriendo Peer2), escriba:

```
send-file Peer1 test.txt
```

**Resultado esperado en Terminal 2**:
```
[INFO] File sent to Peer1: test.txt (size: XX bytes)
```

**Resultado esperado en Terminal 1** (si está viendo los logs):
```
[INFO] FileAttachment received: fileName=test.txt, fileSize=XX bytes, from=Peer2, fileId=<GUID>
[INFO] File saved successfully at: C:\...\received_files\<GUID>_test.txt
```

---

### 📍 Paso 8: Verificar recepción (Terminal 1)

Abra una **Terminal 4** en el mismo directorio de Peer1:

```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"

# Listar archivos recibidos
ls received_files/

# Ver contenido del archivo recibido
Get-ChildItem received_files/ | ForEach-Object { Get-Content $_.FullName }
```

**Salida esperada**:
```
Contenido de prueba
Este es un archivo para demostración
Fue enviado entre peers P2P
```

✅ **¡Éxito!** El archivo fue enviado y recibido correctamente.

---

## 📦 Prueba 2: Archivo más complejo

### Crear un archivo ejecutable/binario

```powershell
# Crear un archivo de imagen (1KB de datos aleatorios)
[byte[]]$bytes = [byte[]](0..255) * 4  # 1024 bytes
[System.IO.File]::WriteAllBytes("$(Get-Location)\test_binary.bin", $bytes)

# Enviar
# (en Terminal 2, donde está Peer2)
send-file Peer1 test_binary.bin

# Verificar integridad
ls received_files/ | Where-Object { $_.Name -like "*binary*" }
```

---

## 🔄 Prueba 3: Envío bidireccional

### Conectar Peer1 a Peer2

**En Terminal 2** (donde está Peer2), escriba:

```
connect localhost 50670
```

**Resultado**:
```
[INFO] Successfully connected to localhost:50670
```

### Enviar archivo desde Peer1 a Peer2

**En Terminal 1** (donde está Peer1), cree un archivo:

```powershell
# Abra Terminal 5
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"

echo "Contenido desde Peer1" > response.txt
```

**Envíelo desde Terminal 1**:

```
send-file Peer2 response.txt
```

**Verifique en Terminal 6**:

```powershell
cd "c:\Users\LENOVO LOQ\Documents\SD-tareas\tarea2\p2p"
ls received_files/
Get-Content (Get-ChildItem received_files/ | Select-Object -Last 1).FullName
```

---

## 🆘 Solución de Problemas

### ❌ Error: "Not connected to peer"
. Asegúrese de haber ejecutado `connect localhost <port>` primero
- Verifique que el puerto sea correcto

### ❌ Error: "File not found"
. Verifique que el archivo existe en el directorio actual
- Use ruta absoluta si es necesario: `send-file Peer1 C:\full\path\to\file.txt`

### ❌ Error: "Address already in use"
. Otro proceso está usando ese puerto
- Use un puerto diferente: `-b 50672`, etc.

### ❌ No se ve "Successfully connected"
- Verificar que Peer1 esté realmente escuchando en el puerto
- Usar netstat: `netstat -ano | findstr 50670`

### ❌ Archivo recibido vacío o corrupto
- Verificar logs para errores de I/O
- Aumentar tamaño de heap si es archivo grande: `java -Xmx2g -jar ...`

---

## 🎯 Resumen de Comandos

| Comando | Función | Ejemplo |
|---------|---------|---------|
| `ping` | Descubrir peers | `ping` |
| `connect` | Conectar a peer | `connect localhost 50671` |
| `disconnect` | Desconectar | `disconnect Peer2` |
| `send-file` | Enviar archivo | `send-file Peer1 archivo.txt` |
| `election` | Elección de líder | `election` |
| `leave` | Salir de la red | `leave` |
| `help` | Ver ayuda | `help` |

---

## 📊 Estructura de Archivos Recibidos

```
proyecto-p2p/
├── received_files/
│   ├── a1b2c3d4-e5f6-7890-abcd-ef1234567890_test.txt
│   ├── xyz789ab-cdef-0123-4567-89abcdef0123_image.png
│   └── ...
├── target/
├── src/
└── ...
```

> **Nota**: El UUID se agrega automáticamente para evitar colisiones de nombres

---

## 🔍 Monitoreo

### Ver logs en tiempo real

```powershell
# Ejecutar con output sin buffer (para ver logs inmediatamente)
java -jar -DpeerName=Peer1 target\p2p.jar -n Peer1 -b 50670 | Tee-Object -Variable log

# O simplemente ejecutar sin | para ver logs en vivo
java -jar -DpeerName=Peer1 target\p2p.jar -n Peer1 -b 50670
```

### Comandos útiles mientras corre

```powershell
# Ver número de bytes enviados hacia la red
netstat -ab | findstr "p2p\|ESTABLISHED"

# Ver procesos Java
Get-Process java

# Ver puertos en uso
netstat -ano | findstr LISTENING
```

---

## ✅ Checklist de Prueba Completa

- [ ] Proyecto compilado exitosamente
- [ ] Peer1 iniciado en puerto 50670
- [ ] Peer2 iniciado en puerto 50671
- [ ] Peers conectados entre sí
- [ ] Archivo de prueba creado
- [ ] Archivo enviado desde Peer2 a Peer1
- [ ] Directorio received_files/ creado
- [ ] Archivo recibido en Peer1
- [ ] Contenido del archivo íntegro
- [ ] Prueba bidireccional completada

---

**¡Listo!** Ahora domina completamente la funcionalidad de envío de archivos en la red P2P. 🚀
