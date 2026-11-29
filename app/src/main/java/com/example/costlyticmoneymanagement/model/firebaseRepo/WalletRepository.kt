package com.example.costlyticmoneymanagement.model.firebaseRepo

import android.util.Log
import com.example.costlyticmoneymanagement.model.data.DashboardUiState
import com.example.costlyticmoneymanagement.model.data.WalletItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction

class WalletRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    fun observeWallets(): Flow<List<WalletItem>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val walletsRef = db.getReference("wallets_table").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    child.getValue(WalletItem::class.java)?.copy(
                        id = child.key ?: ""
                    )
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.d("WalletStatus","onCancelled: observeWallet Repo  -> $error")
                trySend(emptyList())
            }
        }

        walletsRef.addValueEventListener(listener)
        awaitClose { walletsRef.removeEventListener(listener) }
    }

    // Streams available banks from Firebase RTDB ("banks" node)
    fun observeBanks(): Flow<List<String>> = callbackFlow {
        val defaultBanks = listOf(
            "Chase", "PayPal", "Citi", "Bank of America",
            "Jago", "Mandiri", "BCA", "See Other"
        )

        val banksRef = db.getReference("banks")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val firebaseBanks = snapshot.children.mapNotNull {
                    it.getValue(String::class.java)
                }
                trySend(firebaseBanks.ifEmpty { defaultBanks })
            }

            override fun onCancelled(error: DatabaseError) {
                Log.d("WalletStatus","onCancelled: observeBank Repo  -> $error")
                trySend(defaultBanks)
            }
        }

        banksRef.addValueEventListener(listener)
        awaitClose { banksRef.removeEventListener(listener) }
    }

//    fun addAccountBalance(
//        accountItem: DashboardUiState,
//        onResult: (Result<Unit>) -> Unit
//    ) {
//        val uid = auth.currentUser?.uid
//            ?: return onResult(Result.failure(Exception("User not logged in")))
//
//        val accountBalanceRef = db.getReference("add_account_balance").child(uid)
//
//        accountBalanceRef.get()
//            .addOnSuccessListener { snapshot ->
//                // Auto-generates sequential IDs: "0", "1", "2", ...
//                val maxId = snapshot.children
//                    .mapNotNull { it.key?.toIntOrNull() }
//                    .maxOrNull() ?: -1
//
//                val nextId = (maxId + 1).toString()
//                val finalData = accountItem.copy(id = nextId.toInt())
//
//                // Writes the data to Firebase Realtime Database
//                accountBalanceRef.child(nextId).setValue(finalData)
//                    .addOnSuccessListener {
//                        Log.d("AccountBalanceStatus", "Saved at Account balance/$uid/$nextId")
//                        onResult(Result.success(Unit))
//                    }
//                    .addOnFailureListener { e ->
//                        Log.e("AccountBalanceStatus", "Failed to save: ${e.message}", e)
//                        onResult(Result.failure(e))
//                    }
//            }
//            .addOnFailureListener { e ->
//                Log.e("AccountBalanceStatus", "Failed to read IDs: ${e.message}", e)
//                onResult(Result.failure(e))
//            }
//    }


    fun addAccountBalance(
        addedAmount: Double,
        onResult: (Result<Unit>) -> Unit
    ) {
        val uid = auth.currentUser?.uid
            ?: return onResult(Result.failure(Exception("User not logged in")))

        val totalBalanceRef = db.getReference("add_account_balance")
            .child(uid)
            .child("accountBalance")

        totalBalanceRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val currentTotal = currentData.getValue(Double::class.java) ?: 0.0
                currentData.value = currentTotal + addedAmount
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                snapshot: DataSnapshot?
            ) {
                if (error != null) {
                    Log.e("AccountBalanceStatus", "Failed: ${error.message}")
                    onResult(Result.failure(error.toException()))
                } else {
                    Log.d("AccountBalanceStatus", "New Total Balance: ${snapshot?.value}")
                    onResult(Result.success(Unit))
                }
            }
        })
    }

    fun addWallet(
        wallet: WalletItem,
        onResult: (Result<Unit>) -> Unit
    ) {
        val uid = auth.currentUser?.uid
            ?: return onResult(Result.failure(Exception("User not logged in")))

        val userWalletsRef = db.getReference("wallets_table").child(uid)

        userWalletsRef.get()
            .addOnSuccessListener { snapshot ->
                // Find the highest existing integer ID (starts at 0 if none exist)
                val maxId = snapshot.children
                    .mapNotNull { it.key?.toIntOrNull() }
                    .maxOrNull() ?: -1

                val nextId = (maxId + 1).toString() // "0", "1", "2", ...
                val finalWallet = wallet.copy(id = nextId)

                userWalletsRef.child(nextId).setValue(finalWallet)
                    .addOnSuccessListener { onResult(Result.success(Unit)) }
                    .addOnFailureListener { e -> onResult(Result.failure(e)) }
            }
            .addOnFailureListener { e ->
                Log.d("WalletStatus","onCancelled: Add Wallet Repo  -> $e")
                onResult(Result.failure(e))
            }
    }
}