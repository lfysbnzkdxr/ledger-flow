# 保留 Room Entity / DAO（反射与代码生成）
-keep class com.bookkeeping.app.data.db.entity.** { *; }
-keep class com.bookkeeping.app.data.db.dao.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
