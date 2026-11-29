package com.example.costlyticmoneymanagement.model.firebaseRepo

import android.net.Uri
import com.example.costlyticmoneymanagement.model.data.TransactionRecord
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.callbackFlow

class DashboardRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {

//    fun saveTransaction(
//        type: String,           // "Income" or "Expense"
//        amount: String,
//        numericAmount: Double,
//        category: String,
//        description: String,
//        wallet: String,
//        isRepeat: Boolean,
//        onResult: (Result<Unit>) -> Unit
//    ) {
//        val uid = auth.currentUser?.uid
//            ?: return onResult(Result.failure(Exception("User not logged in")))
//
//        val tableName = if (type.equals("Income", ignoreCase = true)) {
//            "table_Income"
//        } else {
//            "table_Expense"
//        }
//
//        val userAccountRef = db.getReference("add_account_balance").child(uid)
//        val entryRef = userAccountRef.child(tableName).push()
//
//        val transactionData = mapOf(
//            "id" to (entryRef.key ?: ""),
//            "type" to type,
//            "amount" to amount,
//            "category" to category,
//            "description" to description,
//            "wallet" to wallet,
//            "isRepeat" to isRepeat,
//            "timestamp" to System.currentTimeMillis()
//        )
//
//        // 1. Save Income or Expense inside add_account_balance/{uid}/{table_Income or table_Expense}/{pushId}
//        entryRef.setValue(transactionData)
//            .addOnSuccessListener {
//                // 2. Atomically add (+amount) or subtract (-amount) in add_account_balance/{uid}/accountBalance
//                val delta = if (type.equals("Income", ignoreCase = true)) {
//                    numericAmount
//                } else {
//                    -numericAmount
//                }
//
//                userAccountRef.child("accountBalance")
//                    .runTransaction(object : Transaction.Handler {
//                        override fun doTransaction(currentData: MutableData): Transaction.Result {
//                            val currentBalance = currentData.getValue(Double::class.java) ?: 0.0
//                            currentData.value = currentBalance + delta
//                            return Transaction.success(currentData)
//                        }
//
//                        override fun onComplete(
//                            error: DatabaseError?,
//                            committed: Boolean,
//                            snapshot: DataSnapshot?
//                        ) {
//                            if (error != null) {
//                                onResult(Result.failure(error.toException()))
//                            } else {
//                                onResult(Result.success(Unit))
//                            }
//                        }
//                    })
//            }
//            .addOnFailureListener { e ->
//                onResult(Result.failure(e))
//            }
//    }

    fun saveTransaction(
        type: String,
        amount: String,
        numericAmount: Double,
        category: String,
        description: String,
        wallet: String,
        isRepeat: Boolean,
        attachmentUri: Uri? = null,
        onResult: (Result<Unit>) -> Unit
    ) {
        val uid = auth.currentUser?.uid
            ?: return onResult(Result.failure(Exception("User not logged in")))
//        val isIncome = type.equals("Income", ignoreCase = true)
//        val tableName = if (type.equals("Income", ignoreCase = true)) {
//            "table_Income"
//        } else {
//            "table_Expense"
//        }

        val isIncome = type.equals("Income", ignoreCase = true)
        val tableName = if (isIncome) "table_Income" else "table_Expense"
        val totalFieldName = if (isIncome) "totalIncome" else "totalExpense"

        val userAccountRef = db.getReference("add_account_balance").child(uid)
        val entryRef = userAccountRef.child(tableName).push()
        val entryId = entryRef.key ?: ""

        fun writeToDatabase(downloadUrl: String) {
            val transactionData = mapOf(
                "id" to entryId,
                "type" to type,
                "amount" to amount,
                "category" to category,
                "description" to description,
                "wallet" to wallet,
                "attachmentUrl" to downloadUrl,
                "isRepeat" to isRepeat,
                "timestamp" to System.currentTimeMillis()
            )

            entryRef.setValue(transactionData)
                .addOnSuccessListener {
                    val delta = if (type.equals("Income", ignoreCase = true)) {
                        numericAmount
                    } else {
                        -numericAmount
                    }

                    userAccountRef.child("accountBalance")
                        .runTransaction(object : Transaction.Handler {
                            override fun doTransaction(currentData: MutableData): Transaction.Result {
                                val currentBalance = currentData.getValue(Double::class.java) ?: 0.0
                                currentData.value = currentBalance + delta
                                return Transaction.success(currentData)
                            }

                            override fun onComplete(
                                error: DatabaseError?,
                                committed: Boolean,
                                snapshot: DataSnapshot?
                            ) {
                                if (error != null) {
                                    onResult(Result.failure(error.toException()))
                                } else {
                                    onResult(Result.success(Unit))
                                }


                                // 3. Atomically increment totalIncome or totalExpense inside add_account_balance/{uid}
                                userAccountRef.child(totalFieldName)
                                    .runTransaction(object : Transaction.Handler {
                                        override fun doTransaction(totalData: MutableData): Transaction.Result {
                                            val currentTotal = totalData.getValue(Double::class.java) ?: 0.0
                                            totalData.value = currentTotal + numericAmount
                                            return Transaction.success(totalData)
                                        }

                                        override fun onComplete(
                                            totalError: DatabaseError?,
                                            totalCommitted: Boolean,
                                            totalSnapshot: DataSnapshot?
                                        ) {
                                            if (totalError != null) {
                                                onResult(Result.failure(totalError.toException()))
                                            } else {
                                                onResult(Result.success(Unit))
                                            }
                                        }
                                    })
                                

                            }
                        })
                }
                .addOnFailureListener { e ->
                    onResult(Result.failure(e))
                }
        }

        if (attachmentUri != null) {
            val fileRef = storage.reference
                .child("transaction_attachments")
                .child(uid)
                .child(entryId)

            fileRef.putFile(attachmentUri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) {
                        task.exception?.let { throw it }
                    }
                    fileRef.downloadUrl
                }
                .addOnSuccessListener { downloadUri ->
                    writeToDatabase(downloadUri.toString())
                }
                .addOnFailureListener { e ->
                    onResult(Result.failure(e))
                }
        } else {
            writeToDatabase("")
        }
    }
    fun observeAccountBalance(): Flow<Double> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(0.0)
            close()
            return@callbackFlow
        }

        val balanceRef = db.getReference("add_account_balance")
            .child(uid)
            .child("accountBalance")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val balance = snapshot.getValue(Double::class.java) ?: 0.0
                trySend(balance)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(0.0)
            }
        }

        balanceRef.addValueEventListener(listener)
        awaitClose { balanceRef.removeEventListener(listener) }
    }
    fun observeTransactions(tableName: String): Flow<List<TransactionRecord>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val ref = db.getReference("add_account_balance").child(uid).child(tableName)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    child.getValue(TransactionRecord::class.java)?.copy(
                        id = child.key ?: ""
                    )
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}