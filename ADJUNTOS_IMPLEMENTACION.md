# Modificación P2P: Soporte para Envío de Adjuntos

## Cambios Realizados

Se ha modificado la aplicación P2P para soportar el envío de archivos (adjuntos) entre peers. Los cambios incluyen:

### 1. **Nueva Clase: FileAttachment.java**
Ubicación: `src/main/java/com/basrikahveci/p2p/peer/network/message/FileAttachment.java`

Una nueva clase `Message` que permite transferir archivos entre peers. Características:
- ✅ Contiene el nombre del archivo
- ✅ Almacena el contenido binario del archivo 
- ✅ Incluye información del remitente (peerName)
- ✅ Genera un ID único para cada archivo (UUID)
- ✅ Registra timestamp de envío
- ✅ Serializable para transmisión por Netty

```java
FileAttachment(String fileName, byte[] fileContent, String senderPeerName)
```

### 2. **Modificaciones en Clase Peer.java**
Se agregaron dos métodos:

#### `handleFileAttachment()`
- Recibe archivos desde otros peers
- Crea directorio `received_files/` automáticamente
- Guarda los archivos en disco con ID único para evitar colisiones
- Registra logs detallados de la operación

#### `sendFileToTarget()`
- Lee un archivo del disco local
- Lo serializa en un mensaje `FileAttachment`
- Lo envía al peer destino especificado
- Verifica que el peer destino esté conectado
- Maneja excepciones (archivo no encontrado, peer no disponible, etc.)

### 3. **Modificaciones en Clase PeerHandle.java**
Se agregó el método:

#### `sendFile(String targetPeerName, String filePath)`
- Interfaz pública para enviar archivos
- Ejecuta la operación en el `peerEventLoopGroup` de forma asincrónica
- Retorna un `CompletableFuture<Void>` para manejar resultado

### 4. **Modificaciones en Clase PeerRunner.java**
Se agregó soporte para el comando `send-file`:

```
send-file <targetPeerName> <filePath>
```

Ejemplo:
```
send-file Peer2 /ruta/a/archivo.txt
```

Se incluye un listener `SendFileFutureListener` que registra:
- ✅ Éxito del envío
- ❌ Fallos con mensaje de error

### 5. **Actualización de Help en Main.java**
Se agregó el nuevo comando en la pantalla de ayuda:
```
send-file peerName filePath   >>> Sends a file to a specific peer
```

## Cómo Usar la Funcionalidad

### Paso 1: Compilar la Aplicación
```bash
mvn clean package
```

### Paso 2: Iniciar los Peers

**Terminal 1 - Peer1:**
```bash
java -jar -DpeerName=Peer1 target/p2p-0.1-SNAPSHOT-jar-with-dependencies.jar -n Peer1 -b 50670
```

**Terminal 2 - Peer2:**
```bash
java -jar -DpeerName=Peer2 target/p2p-0.1-SNAPSHOT-jar-with-dependencies.jar -n Peer2 -b 50671
```

### Paso 3: Conectar los Peers

En **Terminal 1** (Peer1):
```
connect localhost 50671
```

### Paso 4: Crear un Archivo de Prueba

En **Terminal 2** (Peer2):
```bash
echo "Contenido de prueba" > test.txt
```

### Paso 5: Enviar el Archivo

En **Terminal 2** (Peer2):
```
send-file Peer1 test.txt
```

### Paso 6: Verificar la Recepción

El archivo se guardará automáticamente en el directorio `received_files/` del Peer1 con un nombre como:
```
received_files/<UUID>_test.txt
```

## Flujo de Funcionamiento

```
┌─────────────────────────────────────────────────────────────┐
│                      Peer2                                   │
│  Comando: send-file Peer1 test.txt                          │
│                     │                                        │
│                     ▼                                        │
│         1. Lee test.txt del disco                           │
│         2. Lee contenido en byte[]                          │
│         3. Crea objeto FileAttachment                       │
│         4. Busca conexión a Peer1                           │
│         5. Envía FileAttachment por red                     │
│                     │                                        │
│                     │ [Serialización Netty]                 │
│                     │                                        │
│                     ▼                                        │
│                                                              │
└──────────────────────────────────────────────────────────────┘
                       │
                       │ [Red P2P]
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│                      Peer1                                   │
│  6. Recibe FileAttachment en PeerChannelHandler             │
│  7. Llama handleFileAttachment() en Peer                    │
│  8. Crea directorio received_files/                         │
│  9. Escribe contenido en disco                              │
│ 10. Genera nombre: <UUID>_test.txt                          │
│                                                              │
│ Resultado: received_files/<UUID>_test.txt ✅                │
└─────────────────────────────────────────────────────────────┘
```

## Logs Esperados

### Envío (Peer2):
```
[INFO] File sent to Peer1: test.txt (size: 19 bytes)
```

### Recepción (Peer1):
```
[INFO] FileAttachment received: fileName=test.txt, fileSize=19 bytes, from=Peer2, fileId=<UUID>
[INFO] File saved successfully at: /ruta/absoluta/received_files/<UUID>_test.txt
```

## Características Adicionales

- 📁 **Directorio automático**: Se crea `received_files/` si no existe
- 🆔 **UUID único**: Cada archivo recibido tiene ID único para evitar sobrescrituras
- 📊 **Logs detallados**: Información completa de envío y recepción
- ⚡ **Asincrónico**: No bloquea el networking
- 🛡️ **Manejo de errores**: Validaciones de archivo, conexión y errores de I/O
- 📝 **Serializable**: Compatible con protocolo de Netty

## Limitaciones Actuales

- Los archivos se envían solo a peers directamente conectados
- No hay propagación de archivos a través de múltiples hops
- El tamaño del archivo está limitado por la memoria disponible (serialización)
- No hay compresión de archivos

## Posibles Mejoras Futuras

- 🔄 Soporte para envío a través de múltiples hops
- 📦 Compresión de archivos para optimizar ancho de banda
- 📊 Progreso de transferencia para archivos grandes
- 🔐 Cifrado de archivos en tránsito
- ✅ Confirmación de recepción (ACK)
- 📋 Búsqueda de archivos compartidos
