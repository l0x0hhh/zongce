# 仅裁剪多余代码，保留类名和动态创建的数据库及桌面小组件入口。
-dontobfuscate
-keep class com.zongce.app.data.AppDatabase_Impl { *; }
-keep class com.zongce.app.widget.** extends androidx.glance.appwidget.GlanceAppWidget { public <init>(); }
-keep class com.zongce.app.widget.** implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
