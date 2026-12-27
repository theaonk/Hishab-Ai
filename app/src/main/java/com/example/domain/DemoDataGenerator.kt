package com.example.domain

/**
 * Isolated demo dataset used ONLY when Demo Mode is explicitly toggled ON by the user.
 * Never persisted to production Firestore collections.
 */
object DemoDataGenerator {

    fun demoBusiness(userId: String): BusinessProfile = BusinessProfile(
        id = "demo_bismillah_store",
        userId = userId,
        businessName = "বিসমিল্লাহ এন্টারপ্রাইজ (ডেমো)",
        category = "মুদি ও জেনারেল স্টোর",
        address = "মিরপুর-১০, ঢাকা",
        phoneNumber = "01700-000000",
        preferredLanguage = "bn",
        openingCash = 25000.0
    )

    fun demoProducts(userId: String): List<Product> {
        val bizId = "demo_bismillah_store"
        return listOf(
            Product(
                id = "demo_p1", userId = userId, businessId = bizId,
                nameBn = "সয়াবিন তেল", nameEn = "Soybean Oil", unit = "লিটার",
                purchasePrice = 162.0, sellingPrice = 180.0, stockQuantity = 38.0,
                lowStockThreshold = 10.0, openingStock = 40.0
            ),
            Product(
                id = "demo_p2", userId = userId, businessId = bizId,
                nameBn = "মিনিকেট চাল", nameEn = "Miniket Rice", unit = "কেজি",
                purchasePrice = 64.0, sellingPrice = 74.0, stockQuantity = 120.0,
                lowStockThreshold = 25.0, openingStock = 150.0
            ),
            Product(
                id = "demo_p3", userId = userId, businessId = bizId,
                nameBn = "মসুর ডাল", nameEn = "Red Lentils", unit = "কেজি",
                purchasePrice = 118.0, sellingPrice = 135.0, stockQuantity = 4.0,
                lowStockThreshold = 8.0, openingStock = 20.0
            ),
            Product(
                id = "demo_p4", userId = userId, businessId = bizId,
                nameBn = "চিনি", nameEn = "Sugar", unit = "কেজি",
                purchasePrice = 125.0, sellingPrice = 140.0, stockQuantity = 3.0,
                lowStockThreshold = 10.0, openingStock = 25.0
            )
        )
    }

    fun demoParties(userId: String): List<Party> {
        val bizId = "demo_bismillah_store"
        return listOf(
            Party(
                id = "demo_c1", userId = userId, businessId = bizId,
                name = "রহিম উদ্দিন", phone = "01711-223344",
                partyType = PartyType.CUSTOMER.name, balanceDue = 1450.0, totalVolume = 6200.0
            ),
            Party(
                id = "demo_c2", userId = userId, businessId = bizId,
                name = "সালমা বেগম", phone = "01812-556677",
                partyType = PartyType.CUSTOMER.name, balanceDue = 600.0, totalVolume = 3100.0
            ),
            Party(
                id = "demo_s1", userId = userId, businessId = bizId,
                name = "মেঘনা ডিস্ট্রিবিউশন", phone = "01913-889900",
                partyType = PartyType.SUPPLIER.name, balanceDue = 4500.0, totalVolume = 28000.0
            )
        )
    }

    fun demoTransactions(userId: String): List<AccountingTransaction> {
        val bizId = "demo_bismillah_store"
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        return listOf(
            AccountingTransaction(
                id = "demo_t1", userId = userId, businessId = bizId, clientTxId = "demo_1",
                txType = TransactionType.SALE.name, amount = 1800.0, cogsAmount = 1620.0,
                quantity = 10.0, unitPrice = 180.0, paidAmount = 1800.0, dueAmount = 0.0,
                paymentMethod = PaymentMethod.CASH.name, txDateMillis = now - 3600_000L,
                productId = "demo_p1", productName = "সয়াবিন তেল", note = "১০ লিটার তেল নগদ বিক্রি"
            ),
            AccountingTransaction(
                id = "demo_t2", userId = userId, businessId = bizId, clientTxId = "demo_2",
                txType = TransactionType.SALE.name, amount = 1480.0, cogsAmount = 1280.0,
                quantity = 20.0, unitPrice = 74.0, paidAmount = 800.0, dueAmount = 680.0,
                paymentMethod = PaymentMethod.DUE.name, txDateMillis = now - day,
                productId = "demo_p2", productName = "মিনিকেট চাল",
                partyId = "demo_c1", partyName = "রহিম উদ্দিন", note = "রহিমের কাছে চাল বিক্রি (বাকি সহ)"
            ),
            AccountingTransaction(
                id = "demo_t3", userId = userId, businessId = bizId, clientTxId = "demo_3",
                txType = TransactionType.EXPENSE.name, amount = 650.0, cogsAmount = 0.0,
                paidAmount = 650.0, dueAmount = 0.0,
                paymentMethod = PaymentMethod.CASH.name, txDateMillis = now - 7200_000L,
                category = "বিদ্যুৎ বিল", note = "দোকানের বিদ্যুৎ বিল পরিশোধ"
            ),
            AccountingTransaction(
                id = "demo_t4", userId = userId, businessId = bizId, clientTxId = "demo_4",
                txType = TransactionType.PURCHASE.name, amount = 8500.0, cogsAmount = 0.0,
                quantity = 50.0, unitPrice = 170.0, paidAmount = 4000.0, dueAmount = 4500.0,
                paymentMethod = PaymentMethod.BANK.name, txDateMillis = now - 2 * day,
                productId = "demo_p1", productName = "সয়াবিন তেল",
                partyId = "demo_s1", partyName = "মেঘনা ডিস্ট্রিবিউশন", note = "মেঘনা থেকে তেল ক্রয়"
            ),
            AccountingTransaction(
                id = "demo_t5", userId = userId, businessId = bizId, clientTxId = "demo_5",
                txType = TransactionType.SALE.name, amount = 2700.0, cogsAmount = 2360.0,
                quantity = 20.0, unitPrice = 135.0, paidAmount = 2700.0, dueAmount = 0.0,
                paymentMethod = PaymentMethod.BKASH.name, txDateMillis = now - 3 * day,
                productId = "demo_p3", productName = "মসুর ডাল", note = "ডাল বিক্রি (বিকাশ)"
            ),
            AccountingTransaction(
                id = "demo_t6", userId = userId, businessId = bizId, clientTxId = "demo_6",
                txType = TransactionType.EXPENSE.name, amount = 5000.0, cogsAmount = 0.0,
                paidAmount = 5000.0, dueAmount = 0.0,
                paymentMethod = PaymentMethod.CASH.name, txDateMillis = now - 5 * day,
                category = "দোকান ভাড়া", note = "মাসিক দোকান ভাড়া"
            )
        )
    }
}
