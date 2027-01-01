# FieldPunch ProGuard / R8 Rules

# Keep line numbers and source file names for readable crash stack traces
-keepattributes SourceFile,LineNumberTable

# Room Database, DAOs, Entities, TypeConverters, and generated *_Impl classes
-keep class com.fieldpunch.app.data.FieldPunchDatabase { *; }
-keep class com.fieldpunch.app.data.FieldPunchDatabase_Impl { *; }
-keep class com.fieldpunch.app.data.*Dao { *; }
-keep class com.fieldpunch.app.data.*Dao_Impl { *; }
-keep class com.fieldpunch.app.data.*Entity { *; }
-keep class com.fieldpunch.app.data.FieldPunchTypeConverters { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}

# Compose / AndroidX Lifecycle ViewModel & SavedStateHandle constructors
-keep class com.fieldpunch.app.ui.FieldPunchViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(...);
}

# DataStore Preferences & Protobuf
-keep class androidx.datastore.preferences.** { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# CameraX
-keep class androidx.camera.** { *; }
-keepclassmembers class androidx.camera.** { *; }

# AndroidX ExifInterface & FileProvider
-keep class androidx.exifinterface.media.ExifInterface { *; }
-keep class androidx.core.content.FileProvider { *; }
