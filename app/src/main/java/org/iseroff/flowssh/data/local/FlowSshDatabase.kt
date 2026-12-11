package org.iseroff.flowssh.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.iseroff.flowssh.data.local.dao.CommandHistoryDao
import org.iseroff.flowssh.data.local.dao.HostDao
import org.iseroff.flowssh.data.local.dao.QuickCommandDao
import org.iseroff.flowssh.data.local.entity.CommandHistoryEntity
import org.iseroff.flowssh.data.local.entity.HostEntity
import org.iseroff.flowssh.data.local.entity.QuickCommandEntity

@Database(
    entities = [HostEntity::class, QuickCommandEntity::class, CommandHistoryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class FlowSshDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao
    abstract fun quickCommandDao(): QuickCommandDao
    abstract fun commandHistoryDao(): CommandHistoryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `command_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `serverId` INTEGER,
                        `command` TEXT NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`serverId`) REFERENCES `hosts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_command_history_serverId_command` " +
                        "ON `command_history` (`serverId`, `command`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_command_history_serverId` " +
                        "ON `command_history` (`serverId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_command_history_lastUsedAt` " +
                        "ON `command_history` (`lastUsedAt`)"
                )
            }
        }

        fun build(context: Context): FlowSshDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FlowSshDatabase::class.java,
                "flowssh.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
