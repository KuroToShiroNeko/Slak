# Keep Slak Android entry points & system receivers for R8 release shrinking
-keep class in.slak.app.MainActivity { *; }
-keep class in.slak.app.service.SlakNotificationListenerService { *; }
-keep class in.slak.app.widget.SlakGlanceWidgetReceiver { *; }
-keep class in.slak.app.widget.SlakGlanceWidget { *; }

# Keep Jetpack Glance worker/receiver reflection targets
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-dontwarn org.slf4j.**
