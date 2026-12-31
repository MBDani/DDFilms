# DDFilms Notification Worker (Cloudflare Workers)

Sustituto gratuito (**sin tarjeta**, **100.000 peticiones/día**) de la Cloud Function `sendPushNotificationOnCreated`.

Envía notificaciones push en tiempo real mediante la **API HTTP v1 de FCM** verificando el **Firebase ID Token** del usuario autenticado.

## Mejoras incluidas respecto a la Cloud Function anterior
- **Aislamiento de errores por usuario (`Promise.allSettled`)**: un token caducado ya no corta el envío al resto.
- **Limpieza automática de tokens inválidos**: si FCM devuelve `UNREGISTERED`, `INVALID_ARGUMENT` o `NOT_FOUND`, se borra el `fcmToken` de `users/{uid}` en Firestore.
- **Autenticación segura**: valida la firma RS256 del Firebase ID Token y exige que `senderUid` coincida con `token.sub`.
- **Soporte de `movieId`** en el payload `data` (antes se perdía en `functions/index.js`).
- **Cero dependencias en producción**: solo APIs nativas de Workers (`crypto.subtle` y `fetch`).

## Pasos de despliegue

### 1. Generar la clave de cuenta de servicio en Firebase
1. Ve a **Firebase Console → Project Settings → Service accounts**.
2. Pulsa **Generate new private key** y guarda el `.json` descargado (¡no lo subas a Git!).

### 2. Instalar dependencias y hacer login en Cloudflare
```bash
cd cloudflare-worker
npm install
npx wrangler login
```

### 3. Guardar el secreto en Cloudflare
```bash
npx wrangler secret put FIREBASE_SERVICE_ACCOUNT
```
Pega el contenido completo del archivo `.json` descargado en el paso 1.

### 4. Desplegar el Worker
```bash
npx wrangler deploy
```
Cloudflare te devolverá una URL parecida a:
```
https://ddfilms-notifications.<tu-subdominio>.workers.dev
```
Puedes comprobar que funciona abriendo:
```
https://ddfilms-notifications.<tu-subdominio>.workers.dev/health
```

### 5. Configurar la URL en Firebase Remote Config
En **Firebase Console → Remote Config**, crea el parámetro:
- **Key:** `NOTIFICATION_WORKER_URL`
- **Value:** `https://ddfilms-notifications.<tu-subdominio>.workers.dev/notify`

Publica los cambios. La app empezará a usar el Worker automáticamente sin necesidad de recompilar.

### 6. Eliminar la Cloud Function antigua
Una vez verificado que llegan las notificaciones, puedes borrar `sendPushNotificationOnCreated` en:
- **Google Cloud Console → Cloud Run → Servicios → `sendpushnotificationoncreated` → Borrar**
- (O con `firebase functions:delete sendPushNotificationOnCreated --region europe-west1` si reactivas CLI/facturación).
