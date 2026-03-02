package com.book.booklove;

import androidx.annotation.NonNull;
import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@CapacitorPlugin(name = "BookLoveIAP")
public class BookLoveIAPPlugin extends Plugin implements PurchasesUpdatedListener {
    private BillingClient billingClient;
    private PluginCall pendingCall;
    private String pendingProductId;
    private String pendingProductType;
    private Runnable readyAction;

    @Override
    public void load() {
        ensureBillingClient();
    }

    @PluginMethod
    public void purchase(PluginCall call) {
        String productId = call.getString("productId", "").trim();
        if (productId.isEmpty()) {
            call.reject("missing_product");
            return;
        }
        if (pendingCall != null) {
            call.reject("purchase_in_progress");
            return;
        }
        call.setKeepAlive(true);
        pendingCall = call;
        pendingProductId = productId;
        pendingProductType = BillingClient.ProductType.INAPP;
        startConnection(() -> queryAndLaunch(productId, BillingClient.ProductType.INAPP, true));
    }

    private void ensureBillingClient() {
        if (billingClient != null) return;
        billingClient = BillingClient.newBuilder(getContext())
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build()
            )
            .build();
    }

    private void startConnection(Runnable onReady) {
        ensureBillingClient();
        if (billingClient == null) {
            failPending("billing_unavailable");
            return;
        }
        if (billingClient.isReady()) {
            onReady.run();
            return;
        }
        readyAction = onReady;
        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    Runnable action = readyAction;
                    readyAction = null;
                    if (action != null) action.run();
                } else {
                    failPending("billing_unavailable");
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                // Connection will be retried on the next request.
            }
        });
    }

    private void queryAndLaunch(String productId, String productType, boolean allowFallback) {
        pendingProductType = productType;
        QueryProductDetailsParams.Product product =
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(productType)
                .build();
        QueryProductDetailsParams params =
            QueryProductDetailsParams.newBuilder()
                .setProductList(Collections.singletonList(product))
                .build();

        billingClient.queryProductDetailsAsync(params, (result, productDetailsList) -> {
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                failPending("product_lookup_failed");
                return;
            }
            if (productDetailsList == null || productDetailsList.isEmpty()) {
                if (allowFallback) {
                    queryAndLaunch(productId, BillingClient.ProductType.SUBS, false);
                } else {
                    failPending("product_not_found");
                }
                return;
            }

            ProductDetails details = productDetailsList.get(0);
            BillingFlowParams.ProductDetailsParams.Builder detailsBuilder =
                BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(details);

            if (BillingClient.ProductType.SUBS.equals(productType)) {
                List<ProductDetails.SubscriptionOfferDetails> offers = details.getSubscriptionOfferDetails();
                if (offers == null || offers.isEmpty()) {
                    failPending("offer_missing");
                    return;
                }
                detailsBuilder.setOfferToken(offers.get(0).getOfferToken());
            }

            BillingFlowParams flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(detailsBuilder.build()))
                .build();

            if (getActivity() == null) {
                failPending("activity_unavailable");
                return;
            }
            BillingResult launchResult = billingClient.launchBillingFlow(getActivity(), flowParams);
            int launchCode = launchResult.getResponseCode();
            if (launchCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                recoverOwnedPurchase();
                return;
            }
            if (launchCode != BillingClient.BillingResponseCode.OK) {
                failPending("purchase_failed");
            }
        });
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, List<Purchase> purchases) {
        if (pendingCall == null) return;
        int code = billingResult.getResponseCode();
        if (code == BillingClient.BillingResponseCode.USER_CANCELED) {
            failPending("cancelled");
            return;
        }
        if (code == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            recoverOwnedPurchase();
            return;
        }
        if (code != BillingClient.BillingResponseCode.OK) {
            failPending("purchase_failed");
            return;
        }
        if (purchases == null || purchases.isEmpty()) {
            failPending("purchase_failed");
            return;
        }

        Purchase picked = null;
        if (pendingProductId != null) {
            for (Purchase purchase : purchases) {
                List<String> products = purchase.getProducts();
                if (products != null && products.contains(pendingProductId)) {
                    picked = purchase;
                    break;
                }
            }
        }
        if (picked == null) picked = purchases.get(0);
        handleResolvedPurchase(picked);
    }

    private Purchase pickPurchase(List<Purchase> purchases) {
        if (purchases == null || purchases.isEmpty()) return null;
        if (pendingProductId != null) {
            for (Purchase purchase : purchases) {
                List<String> products = purchase.getProducts();
                if (products != null && products.contains(pendingProductId)) {
                    return purchase;
                }
            }
        }
        return purchases.get(0);
    }

    private void recoverOwnedPurchase() {
        String productType = pendingProductType != null ? pendingProductType : BillingClient.ProductType.INAPP;
        queryOwnedPurchase(productType, BillingClient.ProductType.INAPP.equals(productType));
    }

    private void queryOwnedPurchase(String productType, boolean allowFallbackToSubs) {
        if (billingClient == null) {
            failPending("purchase_failed");
            return;
        }
        QueryPurchasesParams params =
            QueryPurchasesParams.newBuilder()
                .setProductType(productType)
                .build();
        billingClient.queryPurchasesAsync(params, (result, purchases) -> {
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                failPending("purchase_failed");
                return;
            }
            Purchase picked = pickPurchase(purchases);
            if (picked == null) {
                if (allowFallbackToSubs) {
                    queryOwnedPurchase(BillingClient.ProductType.SUBS, false);
                } else {
                    failPending("item_already_owned");
                }
                return;
            }
            pendingProductType = productType;
            handleResolvedPurchase(picked);
        });
    }

    private void handleResolvedPurchase(Purchase picked) {
        if (picked.getPurchaseState() == Purchase.PurchaseState.PENDING) {
            JSObject payload = new JSObject();
            payload.put("status", "pending");
            pendingCall.resolve(payload);
            clearPending();
            return;
        }

        if (picked.getPurchaseState() != Purchase.PurchaseState.PURCHASED) {
            failPending("purchase_failed");
            return;
        }

        final Purchase finalPurchase = picked;
        // In-app ticket products are consumed by backend after verification.
        // Acknowledging here can block repurchase if consume fails.
        boolean isInApp = BillingClient.ProductType.INAPP.equals(pendingProductType);
        if (!isInApp && !finalPurchase.isAcknowledged()) {
            AcknowledgePurchaseParams params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(finalPurchase.getPurchaseToken())
                .build();
            billingClient.acknowledgePurchase(params, ackResult -> {
                if (ackResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    resolvePurchase(finalPurchase);
                } else {
                    failPending("purchase_failed");
                }
            });
        } else {
            resolvePurchase(finalPurchase);
        }
    }

    private void resolvePurchase(Purchase purchase) {
        if (pendingCall == null) return;
        JSObject receipt = new JSObject();
        List<String> products = purchase.getProducts() == null ? new ArrayList<>() : purchase.getProducts();
        receipt.put("products", products);
        receipt.put("purchaseToken", purchase.getPurchaseToken());
        receipt.put("orderId", purchase.getOrderId());
        receipt.put("packageName", purchase.getPackageName());
        receipt.put("purchaseTime", purchase.getPurchaseTime());
        receipt.put("acknowledged", purchase.isAcknowledged());
        receipt.put("signature", purchase.getSignature());
        receipt.put("originalJson", purchase.getOriginalJson());

        JSObject payload = new JSObject();
        payload.put("receipt", receipt.toString());
        payload.put("productId", pendingProductId != null ? pendingProductId : (products.isEmpty() ? "" : products.get(0)));
        if (purchase.getOrderId() != null) {
            payload.put("transactionId", purchase.getOrderId());
        }
        pendingCall.resolve(payload);
        clearPending();
    }

    private void failPending(String code) {
        if (pendingCall != null) {
            pendingCall.reject(code);
            clearPending();
        }
    }

    private void clearPending() {
        if (pendingCall != null) {
            pendingCall.setKeepAlive(false);
        }
        pendingCall = null;
        pendingProductId = null;
        pendingProductType = null;
        readyAction = null;
    }
}
