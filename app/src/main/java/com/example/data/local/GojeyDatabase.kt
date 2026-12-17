package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AppSettingDao
import com.example.data.local.dao.AuditLogDao
import com.example.data.local.dao.EqubGroupDao
import com.example.data.local.dao.MemberDao
import com.example.data.local.dao.PaymentDao
import com.example.data.local.dao.RoundDao
import com.example.data.local.dao.TicketDao
import com.example.data.local.dao.WinnerHistoryDao
import com.example.data.local.entity.AppSettingEntity
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.RoundEntity
import com.example.data.local.entity.TicketEntity
import com.example.data.local.entity.WinnerHistoryEntity

@Database(
    entities = [
        EqubEntity::class,
        MemberEntity::class,
        GuarantorEntity::class,
        TicketEntity::class,
        RoundEntity::class,
        PaymentEntity::class,
        WinnerHistoryEntity::class,
        AuditLogEntity::class,
        AppSettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GojeyDatabase : RoomDatabase() {

    abstract fun equbGroupDao(): EqubGroupDao
    abstract fun memberDao(): MemberDao
    abstract fun ticketDao(): TicketDao
    abstract fun roundDao(): RoundDao
    abstract fun paymentDao(): PaymentDao
    abstract fun winnerHistoryDao(): WinnerHistoryDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun appSettingDao(): AppSettingDao

    companion object {
        const val DATABASE_NAME = "gojey_equb_offline.db"

        @Volatile
        private var INSTANCE: GojeyDatabase? = null

        fun getInstance(context: Context): GojeyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GojeyDatabase::class.java,
                    DATABASE_NAME
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            ensurePartialIndexes(db)
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys = ON")
                            ensurePartialIndexes(db)
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        fun ensurePartialIndexes(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_approved_payment_ticket_round " +
                    "ON payments(ticketId, roundNumber) WHERE status = 'APPROVED'"
            )
        }
    }
}
