# 保留 Room Entity / DAO（反射与代码生成）
-keep class io.github.lfysbnzkdxr.ledgerflow.app.data.db.entity.** { *; }
-keep class io.github.lfysbnzkdxr.ledgerflow.app.data.db.dao.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
