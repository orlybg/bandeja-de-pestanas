# Bandeja de pestañas

App local para recibir los enlaces que Chrome comparte desde Android. Requiere Android 8 o posterior.

La versión 1.1 corrige un fallo al abrir la app desde **Compartir pestañas**. Si instalaste la prueba 1.0, elige **Bandeja de pestañas 1.1** en el menú de Android. Esta compilación se instala en paralelo y las capturas nuevas aparecen en su propia bandeja.

## Uso

1. En la vista de pestañas de Chrome, abre **Seleccionar pestañas**. Marca las que quieres guardar o elige **Seleccionar todo**. Toca **Compartir pestañas** y elige **Bandeja de pestañas 1.1** en el menú de Android.
2. Compara el número de enlaces recibidos con tu selección. Guarda la captura. Si Chrome muestra pestañas en **Inactivas**, restáuralas a la vista principal para incluirlas. Repite por ventana o en lotes si hace falta.
3. Elige **Guardar respaldo JSON** y selecciona Descargas o un proveedor como Drive si está disponible en el selector de Android. Abre el archivo o confirma que la app pudo leer la copia. Para revisar y clasificar enlaces, elige **Guardar lista Markdown**.
4. Vuelve a Chrome y usa **Cerrar todas las pestañas** cuando hayas respaldado toda la ventana. Para una captura parcial, selecciona y cierra únicamente ese lote.

La app conserva los enlaces web que Chrome entrega. Chrome puede omitir pestañas vacías o internas y compartir una URL canónica. El respaldo JSON conserva capturas, orden y duplicados. Markdown agrupa por dominio y muestra cada URL distinta con su número de apariciones. La app funciona sin permisos de Internet, accesibilidad ni almacenamiento general. Los archivos exportados se guardan fuera de la app en la ubicación que elijas.

## Compilación

Necesitas JDK 17 o posterior, Android SDK Platform 35, Android SDK Build-Tools 35.0.0, Python 3 y zip. Ejecuta:

```bash
./build.sh /ruta/al/android-sdk
```

El script genera `dist/pestanas-unsigned.apk`. Para instalar una compilación propia, fírmala con una clave que controles:

```bash
/ruta/al/android-sdk/build-tools/35.0.0/apksigner sign \
  --ks /ruta/a/tu-clave.p12 --out dist/bandeja-de-pestanas.apk dist/pestanas-unsigned.apk
```

Conserva esa clave para publicar actualizaciones sobre la misma instalación.
