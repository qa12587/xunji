# 寻记 —— R8 规则

# ---- OkHttp / Okio ----
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---- kotlinx.serialization ----
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.xunji.note.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.xunji.note.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.xunji.note.data.**$$serializer { *; }

# ---- 导航路由（Route 及其子类）----
# 为什么必须有这一段（2026-12-18 真机 crash 确诊）：
#   Activity 被 stop 时会把导航返回栈序列化保存（onSaveInstanceState），
#   Route 是 @Serializable sealed interface，靠子类的 serializer 做多态分发。
#   只 keep 了 data 包的话，新加的 Route 子类（例如 Route.TagsManage）的 serializer
#   会被 R8 裁掉 —— 表现为：
#     Serializer for subclass 'c32' is not found in the polymorphic scope of 'g32'
#   崩溃点在 onSaveInstanceState，**只在 release（混淆）包里出现，debug 测不出来**。
#   所以整个 nav 包按序列化需求整体保留。
-keepclassmembers class com.xunji.note.ui.nav.** {
    *** Companion;
}
-keepclasseswithmembers class com.xunji.note.ui.nav.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.xunji.note.ui.nav.**$$serializer { *; }
-keep class com.xunji.note.ui.nav.Route { *; }
-keep class com.xunji.note.ui.nav.Route$* { *; }

# ---- 数据模型（序列化对象按名保留）----
-keep class com.xunji.note.data.Note { *; }
-keep class com.xunji.note.data.TodoItem { *; }
-keep class com.xunji.note.data.Folder { *; }
-keep class com.xunji.note.data.AppSettings { *; }
-keep class com.xunji.note.data.NoteBackupFile { *; }

# ---- Miuix / Compose 的 AAR 自带 consumer rules，这里仅兜底 ----
-dontwarn top.yukonga.miuix.kmp.**
