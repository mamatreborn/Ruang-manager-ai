package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.AccountStatus
import com.example.data.model.AuthMethod
import com.example.data.model.GroupMode
import com.example.data.model.NoteCategory
import com.example.data.model.ProxyProtocol
import com.example.data.model.ServiceProvider

class WorkspaceTypeConverters {
    @TypeConverter fun fromProvider(v: ServiceProvider): String = v.name
    @TypeConverter fun toProvider(v: String): ServiceProvider = ServiceProvider.valueOf(v)

    @TypeConverter fun fromAuthMethod(v: AuthMethod): String = v.name
    @TypeConverter fun toAuthMethod(v: String): AuthMethod = AuthMethod.valueOf(v)

    @TypeConverter fun fromStatus(v: AccountStatus): String = v.name
    @TypeConverter fun toStatus(v: String): AccountStatus = AccountStatus.valueOf(v)

    @TypeConverter fun fromGroupMode(v: GroupMode): String = v.name
    @TypeConverter fun toGroupMode(v: String): GroupMode = GroupMode.valueOf(v)

    @TypeConverter fun fromProxyProtocol(v: ProxyProtocol): String = v.name
    @TypeConverter fun toProxyProtocol(v: String): ProxyProtocol = ProxyProtocol.valueOf(v)

    @TypeConverter fun fromNoteCategory(v: NoteCategory): String = v.name
    @TypeConverter fun toNoteCategory(v: String): NoteCategory = NoteCategory.valueOf(v)
}

@Database(
    entities = [
        AiAccountEntity::class,
        AgentGroupEntity::class,
        GroupMemberEntity::class,
        GroupMessageEntity::class,
        ProxyNodeEntity::class,
        NotebookEntryEntity::class,
        PromptShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(WorkspaceTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun aiAccountDao(): AiAccountDao
    abstract fun agentGroupDao(): AgentGroupDao
    abstract fun proxyDao(): ProxyDao
    abstract fun notebookDao(): NotebookDao
    abstract fun promptShortcutDao(): PromptShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "dl_ruang_manager.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
