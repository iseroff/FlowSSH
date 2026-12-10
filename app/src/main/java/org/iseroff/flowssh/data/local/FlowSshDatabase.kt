package org.iseroff.flowssh.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import org.iseroff.flowssh.data.local.dao.HostDao
import org.iseroff.flowssh.data.local.dao.QuickCommandDao
import org.iseroff.flowssh.data.local.entity.HostEntity
import org.iseroff.flowssh.data.local.entity.QuickCommandEntity

@Database(
    entities = [HostEntity::class, QuickCommandEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FlowSshDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao
    abstract fun quickCommandDao(): QuickCommandDao

    companion object {
        fun build(context: Context): FlowSshDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FlowSshDatabase::class.java,
                "flowssh.db"
            ).build()
    }
}
