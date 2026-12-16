package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.ColorFilter
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.FirozaApplication
import com.example.R
import com.example.i18n.AppLang
import com.example.i18n.I18nDict
import com.example.i18n.StrKey
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DailySummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailySummaryWidget()
}

class DailySummaryWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            (context.applicationContext as FirozaApplication).repository.loadWidgetSnapshot()
        }
        provideContent {
            GlanceTheme {
                DailySummaryContent(context, snapshot)
            }
        }
    }
}

@Composable
private fun DailySummaryContent(context: Context, s: WidgetSnapshot) {
    val bn = s.lang == AppLang.BN
    val title = I18nDict.get(StrKey.dashboard, s.lang)

    FirozaWidgetShell(
        title = title,
        subtitle = s.businessName,
        headerAction = {
            Box(
                modifier = GlanceModifier
                    .height(30.dp)
                    .cornerRadius(10.dp)
                    .background(WidgetPalette.card)
                    .clickable(actionRunCallback<ToggleLangWidgetAction>())
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (bn) "EN" else "বাংলা",
                    style = TextStyle(
                        color = WidgetPalette.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        },
        onHeaderClick = actionStartActivity(
            WidgetOverlayOps.overlayIntent(context, WidgetOverlayOps.OP_QUICK_SALE)
        )
    ) {
        if (!s.signedIn) {
            SignedOutWidgetState(context, s.lang)
            return@FirozaWidgetShell
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WidgetStatTile(
                    label = I18nDict.get(StrKey.todaySales, s.lang),
                    value = Formatters.money(s.todaySales),
                    valueColor = WidgetPalette.primary,
                    modifier = GlanceModifier.defaultWeight(),
                    onClick = actionStartActivity(
                        WidgetOverlayOps.overlayIntent(context, WidgetOverlayOps.OP_QUICK_SALE)
                    )
                )
                Spacer(GlanceModifier.width(8.dp))
                WidgetStatTile(
                    label = I18nDict.get(StrKey.monthSales, s.lang),
                    value = Formatters.money(s.monthSales),
                    modifier = GlanceModifier.defaultWeight(),
                    onClick = actionStartActivity(
                        WidgetDeepLinks.launchIntent(context, "SALES")
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WidgetStatTile(
                    label = I18nDict.get(StrKey.cashInHand, s.lang),
                    value = Formatters.money(s.cashInHand),
                    valueColor = if (s.cashInHand > 0.01) WidgetPalette.warning else WidgetPalette.success,
                    modifier = GlanceModifier.defaultWeight(),
                    onClick = actionStartActivity(
                        WidgetOverlayOps.overlayIntent(
                            context,
                            if (s.isAdmin) WidgetOverlayOps.OP_DEPOSIT else WidgetOverlayOps.OP_COLLECT_PAYMENT
                        )
                    )
                )
                Spacer(GlanceModifier.width(8.dp))
                WidgetStatTile(
                    label = I18nDict.get(StrKey.retailerDue, s.lang),
                    value = Formatters.money(s.totalRetailerDue),
                    valueColor = if (s.totalRetailerDue > 0.01) WidgetPalette.error else WidgetPalette.success,
                    modifier = GlanceModifier.defaultWeight(),
                    onClick = actionStartActivity(
                        WidgetOverlayOps.overlayIntent(context, WidgetOverlayOps.OP_COLLECT_PAYMENT)
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(36.dp)
                        .cornerRadius(12.dp)
                        .background(WidgetPalette.primary)
                        .clickable(
                            actionStartActivity(
                                WidgetOverlayOps.overlayIntent(
                                    context,
                                    WidgetOverlayOps.OP_QUICK_SALE,
                                    autoScan = true
                                )
                            )
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_scanner),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(WidgetPalette.onPrimary),
                        modifier = GlanceModifier.size(16.dp)
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = I18nDict.get(StrKey.newSale, s.lang),
                        maxLines = 1,
                        style = TextStyle(
                            color = WidgetPalette.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(GlanceModifier.width(8.dp))

                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(36.dp)
                        .cornerRadius(12.dp)
                        .background(WidgetPalette.primaryContainer)
                        .clickable(
                            actionStartActivity(
                                WidgetOverlayOps.overlayIntent(context, WidgetOverlayOps.OP_COLLECT_PAYMENT)
                            )
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = I18nDict.get(StrKey.collectPayment, s.lang),
                        maxLines = 1,
                        style = TextStyle(
                            color = WidgetPalette.onPrimaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
