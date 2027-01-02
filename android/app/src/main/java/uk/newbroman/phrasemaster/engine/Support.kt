package uk.newbroman.phrasemaster.engine

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * BASELINE items 1 and 2: Feedback opens the app's own Google Play page, and three optional supporter payments
 * (supporter_small / _medium / _large, one-time INAPP, consumed at once so they can be given again, unlocking
 * nothing). Both show only in a copy installed from Google Play, and the payments only once Play has returned
 * the products; names and prices come from the Play Console. Never "donate", never a link to another way of paying.
 */
class Support(private val context: Context, private val onChange: () -> Unit) : PurchasesUpdatedListener {
    companion object {
        val IDS = listOf("supporter_small", "supporter_medium", "supporter_large")
        const val PLAY_STORE = "com.android.vending"

        fun installedFromPlay(context: Context): Boolean = try {
            val pm = context.packageManager
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            else @Suppress("DEPRECATION") pm.getInstallerPackageName(context.packageName)
            installer == PLAY_STORE
        } catch (_: Exception) { false }

        /** the app's own page in the Play Store app (what testers write there reaches Martin privately) */
        fun openStorePage(context: Context) {
            val id = context.packageName
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
                    .setPackage(PLAY_STORE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    val fromPlay = installedFromPlay(context)
    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null

    /** products in tier order, once Play has answered; empty outside a Play install */
    var products: List<ProductDetails> = emptyList(); private set
    var thanked = false; private set

    private fun changed() = main.post(onChange)

    fun start() {
        if (!fromPlay) return
        val c = client ?: BillingClient.newBuilder(context).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build().also { client = it }
        if (c.isReady) { refresh(c); return }
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) { if (r.responseCode == BillingClient.BillingResponseCode.OK) refresh(c) }
            override fun onBillingServiceDisconnected() {}
        })
    }

    fun end() { runCatching { client?.endConnection() }; client = null }

    private fun refresh(c: BillingClient) {
        val params = QueryProductDetailsParams.newBuilder().setProductList(IDS.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build()
        }).build()
        c.queryProductDetailsAsync(params) { r, result ->
            if (r.responseCode == BillingClient.BillingResponseCode.OK) {
                val got = result.productDetailsList.filter { it.oneTimePurchaseOfferDetails != null }.associateBy { it.productId }
                products = IDS.mapNotNull { got[it] }
                changed()
            }
        }
        // a payment left unconsumed (app closed mid-way) is consumed now
        c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { r, list ->
            if (r.responseCode == BillingClient.BillingResponseCode.OK) consume(list, quiet = true)
        }
    }

    fun price(p: ProductDetails): String = p.oneTimePurchaseOfferDetails?.formattedPrice ?: ""

    fun buy(activity: Activity, p: ProductDetails) {
        val c = client ?: return
        c.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(p).build())).build())
    }

    override fun onPurchasesUpdated(r: BillingResult, purchases: MutableList<Purchase>?) {
        if (r.responseCode == BillingClient.BillingResponseCode.OK) consume(purchases.orEmpty(), quiet = false)
    }

    private fun consume(list: List<Purchase>, quiet: Boolean) {
        val c = client ?: return
        for (p in list) if (p.purchaseState == Purchase.PurchaseState.PURCHASED && p.products.any { it in IDS }) {
            c.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _, _ -> }
            if (!quiet) { thanked = true; changed() }
        }
    }
}
