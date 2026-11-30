# YazPac-RanMan para Android

App Android (APK) con Capacitor, con multijugador por Bluetooth entre dos móviles.

## Compilar sin instalar nada (solo con GitHub)
1. Crea un repositorio nuevo en github.com y sube TODO el contenido de esta carpeta (incluida la carpeta .github).
2. Pestaña "Actions" > "Build APK" > "Run workflow".
3. Al terminar (5-8 min) descarga "YazPac-RanMan-apk" (contiene app-debug.apk), pásalo al móvil e instálalo (permite "orígenes desconocidos").

## Compilar en tu PC (Node 18+, Java 17, Android Studio/SDK)
    npm install
    npx cap add android
    mkdir -p android/app/src/main/java/com/yazpac/ranman && cp native/*.java android/app/src/main/java/com/yazpac/ranman/
    (añade los permisos Bluetooth al AndroidManifest como hace .github/workflows/android.yml)
    npx cap sync android
    cd android && ./gradlew assembleDebug

## Jugar por Bluetooth
1. Instala el APK en los dos móviles y EMPAREJALOS antes en Ajustes > Bluetooth de Android.
2. Menú > Multijugador Bluetooth. Uno pulsa "Crear partida" y el otro "Unirme" y elige el nombre del primer móvil.
3. Empieza solo al conectar. El que crea la partida es el jugador 1 y manda la dificultad y el mapa.
