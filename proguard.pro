# R8: убираем неиспользуемый код (в основном лишние части ZXing). Имена не переименовываем —
# так отчёты об ошибках остаются читаемыми.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*
# компоненты из манифеста (Activity, Receiver, Provider, JobService, TileService, Widget) — aapt2 добавляет правила сам;
# на всякий случай держим весь пакет приложения целиком: он маленький
-keep class ru.moykruz.app.** { *; }
-dontwarn javax.annotation.**
