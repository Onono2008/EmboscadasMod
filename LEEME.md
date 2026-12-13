# Emboscadas (Fabric 1.21.11, requiere VexBot y Fabric API)

## Compilar
Sin instalar nada: sube todo (incluida la carpeta .github) a un repositorio de GitHub,
abre Actions > build y descarga el artefacto `arena-bots`.
En tu PC: con JDK 21 y Gradle 9.2.1, ejecuta `gradle build` (el .jar sale en build/libs).

## Usar
Activa los comandos en el mundo y pon en `mods` este .jar, VexBot y Fabric API.
- `/emboscada` abre el menu.
- `/emboscada guardar <nombre>` guarda o sobrescribe un kit con tu inventario.
- Para editar un kit: daselo, cambia el inventario y guardalo con el mismo nombre.
- Dar un kit REEMPLAZA tu inventario.
- Juegas tu mundo normal: las emboscadas vienen activadas, llegan sin aviso y por detras, cada 5 a 15 min.

## Si los bots no aparecen o no atacan
La sintaxis de VexBot no se ha probado. Escribe `/vexbot ` y pulsa Tab, y corrige
`spawnCmd`, `enemyCmd` o `allyCmd` en `config/arenabots.json` (con el juego cerrado).
Variables: {bot} {player} {x} {y} {z}. `enemyCmd` esta vacio: se confia en el
auto-target de VexBot; si no atacan, pon ahi la orden de ataque.
