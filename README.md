# Nebula Client (Fabric 1.21.4)

Menu: **prawy Shift**. Bind: środkowy przycisk myszy na module (ESC usuwa). „Edit HUD” otwiera edytor położenia.

## Budowanie
Wymagane: JDK 21 i Gradle 8.12 (albo IntelliJ IDEA, który pobierze Gradle sam).

    gradle build

Plik `build/libs/nebula-client-1.0.0.jar` wrzuć do `.minecraft/mods` razem z Fabric API.
Potrzebny Fabric Loader dla 1.21.4.

Bez instalowania czegokolwiek: wrzuć folder na GitHub, zakładka Actions zbuduje jar
(artefakt `nebula-client`).
