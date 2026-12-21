package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.models.ExecutionMode
import com.example.ui.screens.LabsTool
import com.example.ui.screens.TradeSubWorkspace
import com.example.ui.theme.DropdownTabTextStyle
import com.example.ui.theme.LgColors

enum class TopNavMenuGroup {
    HOME_AI,
    TRADE_BOT,
    NICEHASH_TOOLKIT,
    RESEARCH,
    MINER_TOOLS,
    VAULT_ACCOUNT
}

private data class TopNavSubItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val tag: String,
    val brandLogo: PartnerBrand? = null,
    val onClick: () -> Unit
)

private data class TopNavGroupSection(
    val group: TopNavMenuGroup,
    val title: String,
    val icon: ImageVector,
    val tag: String,
    val items: List<TopNavSubItem>
)

@Composable
fun GroupedTopTabsDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    isHomeActive: Boolean,
    isCommandCenterActive: Boolean = false,
    isTradeActive: Boolean,
    isNiceHashActive: Boolean = false,
    isAdvisorActive: Boolean,
    isLabsActive: Boolean,
    isVaultActive: Boolean,
    executionMode: ExecutionMode,
    selectedTradeWorkspace: TradeSubWorkspace,
    selectedLabsTool: LabsTool,
    onSelectHome: () -> Unit,
    onSelectCommandCenter: () -> Unit = {},
    onSelectNiceHash: () -> Unit = {},
    onSelectAdvisor: () -> Unit,
    onSelectTradeWorkspace: (TradeSubWorkspace) -> Unit,
    onSelectLabsTool: (LabsTool) -> Unit,
    onSelectVault: () -> Unit,
    onOpenExchangeConfig: () -> Unit,
    onOpenMembership: () -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val sections = remember(
        isHomeActive,
        isCommandCenterActive,
        onSelectCommandCenter,
        isTradeActive,
        isNiceHashActive,
        isAdvisorActive,
        isLabsActive,
        isVaultActive,
        executionMode,
        selectedTradeWorkspace,
        selectedLabsTool
    ) {
        listOf(
            TopNavGroupSection(
                group = TopNavMenuGroup.HOME_AI,
                title = "HOME & AI",
                icon = Icons.Filled.Home,
                tag = "dropdown_group_home_ai",
                items = listOf(
                    TopNavSubItem(
                        label = "Home Dashboard",
                        icon = Icons.Filled.Home,
                        selected = isHomeActive,
                        tag = "dropdown_tab_home",
                        onClick = onSelectHome
                    ),
                    TopNavSubItem(
                        label = "Command Center",
                        icon = Icons.Filled.Analytics,
                        selected = isCommandCenterActive,
                        tag = "dropdown_tab_command_center",
                        onClick = onSelectCommandCenter
                    ),
                    TopNavSubItem(
                        label = "Trading Advisor",
                        icon = Icons.Filled.AutoAwesome,
                        selected = isAdvisorActive,
                        tag = "dropdown_tab_advisor",
                        onClick = onSelectAdvisor
                    )
                )
            ),
            TopNavGroupSection(
                group = TopNavMenuGroup.TRADE_BOT,
                title = "TRADE & BOT",
                icon = Icons.Filled.CandlestickChart,
                tag = "dropdown_group_trade_bot",
                items = listOf(
                    TopNavSubItem(
                        label = if (executionMode == ExecutionMode.LIVE) "Live Order Desk" else "Order Desk",
                        icon = Icons.Filled.CandlestickChart,
                        selected = isTradeActive && selectedTradeWorkspace == TradeSubWorkspace.ORDER,
                        tag = "dropdown_tab_trade",
                        onClick = { onSelectTradeWorkspace(TradeSubWorkspace.ORDER) }
                    ),
                    TopNavSubItem(
                        label = "Strategies",
                        icon = Icons.Filled.Tune,
                        selected = isTradeActive && selectedTradeWorkspace == TradeSubWorkspace.STRATEGIES,
                        tag = "dropdown_tab_strategies",
                        onClick = { onSelectTradeWorkspace(TradeSubWorkspace.STRATEGIES) }
                    ),
                    TopNavSubItem(
                        label = "Backtest Lab",
                        icon = Icons.Filled.QueryStats,
                        selected = isTradeActive && selectedTradeWorkspace == TradeSubWorkspace.BACKTEST,
                        tag = "dropdown_tab_backtest",
                        onClick = { onSelectTradeWorkspace(TradeSubWorkspace.BACKTEST) }
                    ),
                    TopNavSubItem(
                        label = "Autopilot Analytics",
                        icon = Icons.Filled.TrendingUp,
                        selected = isTradeActive && selectedTradeWorkspace == TradeSubWorkspace.ANALYTICS,
                        tag = "dropdown_tab_autopilot_analytics",
                        onClick = { onSelectTradeWorkspace(TradeSubWorkspace.ANALYTICS) }
                    )
                )
            ),
            TopNavGroupSection(
                group = TopNavMenuGroup.RESEARCH,
                title = "RESEARCH",
                icon = Icons.Filled.Analytics,
                tag = "dropdown_group_research",
                items = listOf(
                    TopNavSubItem(
                        label = "Market Analysis",
                        icon = Icons.Filled.Analytics,
                        selected = isLabsActive && selectedLabsTool == LabsTool.ANALYSIS,
                        tag = "dropdown_tab_research_analysis",
                        onClick = { onSelectLabsTool(LabsTool.ANALYSIS) }
                    ),
                    TopNavSubItem(
                        label = "Screener & Watchlist",
                        icon = Icons.Filled.Search,
                        selected = isLabsActive && selectedLabsTool == LabsTool.SCREENER,
                        tag = "dropdown_tab_research_screener",
                        onClick = { onSelectLabsTool(LabsTool.SCREENER) }
                    ),
                    TopNavSubItem(
                        label = "Breakouts",
                        icon = Icons.Filled.TrendingUp,
                        selected = isLabsActive && selectedLabsTool == LabsTool.BREAKOUT,
                        tag = "dropdown_tab_breakouts",
                        onClick = { onSelectLabsTool(LabsTool.BREAKOUT) }
                    ),
                    TopNavSubItem(
                        label = "Arbitrage Scanner",
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        selected = isLabsActive && selectedLabsTool == LabsTool.ARBITRAGE,
                        tag = "dropdown_tab_arbitrage",
                        onClick = { onSelectLabsTool(LabsTool.ARBITRAGE) }
                    ),
                    TopNavSubItem(
                        label = "DEX & Research",
                        icon = Icons.Filled.Search,
                        selected = isLabsActive && selectedLabsTool == LabsTool.DEX_RESEARCH,
                        tag = "dropdown_tab_dex",
                        onClick = { onSelectLabsTool(LabsTool.DEX_RESEARCH) }
                    ),
                    TopNavSubItem(
                        label = "Price Alerts",
                        icon = Icons.Filled.NotificationsActive,
                        selected = isLabsActive && selectedLabsTool == LabsTool.ALERTS,
                        tag = "dropdown_tab_research_alerts",
                        onClick = { onSelectLabsTool(LabsTool.ALERTS) }
                    )
                )
            ),
            TopNavGroupSection(
                group = TopNavMenuGroup.NICEHASH_TOOLKIT,
                title = "ADAPTIVE MINER",
                icon = Icons.Filled.Bolt,
                tag = "dropdown_group_adaptive_miner",
                items = listOf(
                    TopNavSubItem(
                        label = "Adaptive Miner · NiceHash Strategy Lab",
                        icon = Icons.Filled.Bolt,
                        selected = isNiceHashActive,
                        tag = "dropdown_tab_adaptive_miner",
                        brandLogo = PartnerBrand.NICEHASH,
                        onClick = onSelectNiceHash
                    )
                )
            ),
            TopNavGroupSection(
                group = TopNavMenuGroup.MINER_TOOLS,
                title = "MINER & TOOLS",
                icon = Icons.Filled.Memory,
                tag = "dropdown_group_miner_tools",
                items = listOf(
                    TopNavSubItem(
                        label = "Universal Miner Hub",
                        icon = Icons.Filled.Memory,
                        selected = isLabsActive && selectedLabsTool == LabsTool.MINING,
                        tag = "dropdown_tab_miner",
                        onClick = { onSelectLabsTool(LabsTool.MINING) }
                    ),
                    TopNavSubItem(
                        label = "DCA Simulator",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        selected = isLabsActive && selectedLabsTool == LabsTool.DCA_SIM,
                        tag = "dropdown_tab_research_dca",
                        onClick = { onSelectLabsTool(LabsTool.DCA_SIM) }
                    ),
                    TopNavSubItem(
                        label = "Rebalancer",
                        icon = Icons.Filled.Balance,
                        selected = isLabsActive && selectedLabsTool == LabsTool.REBALANCER,
                        tag = "dropdown_tab_research_rebalancer",
                        onClick = { onSelectLabsTool(LabsTool.REBALANCER) }
                    ),
                    TopNavSubItem(
                        label = "Tax Lots",
                        icon = Icons.Filled.ReceiptLong,
                        selected = isLabsActive && selectedLabsTool == LabsTool.TAX_LOTS,
                        tag = "dropdown_tab_research_tax_lots",
                        onClick = { onSelectLabsTool(LabsTool.TAX_LOTS) }
                    ),
                    TopNavSubItem(
                        label = "Earn & Risk",
                        icon = Icons.Filled.Savings,
                        selected = isLabsActive && selectedLabsTool == LabsTool.EARN_RISK,
                        tag = "dropdown_tab_earn_risk",
                        onClick = { onSelectLabsTool(LabsTool.EARN_RISK) }
                    ),
                    TopNavSubItem(
                        label = "Widgets",
                        icon = Icons.Filled.Widgets,
                        selected = isLabsActive && selectedLabsTool == LabsTool.WIDGETS,
                        tag = "dropdown_tab_research_widgets",
                        onClick = { onSelectLabsTool(LabsTool.WIDGETS) }
                    ),
                    TopNavSubItem(
                        label = "Sports Leagues",
                        icon = Icons.Filled.SportsScore,
                        selected = isLabsActive && selectedLabsTool == LabsTool.SPORTS,
                        tag = "dropdown_tab_sports",
                        onClick = { onSelectLabsTool(LabsTool.SPORTS) }
                    )
                )
            ),
            TopNavGroupSection(
                group = TopNavMenuGroup.VAULT_ACCOUNT,
                title = "VAULT & ACCOUNT",
                icon = Icons.Filled.AccountBalanceWallet,
                tag = "dropdown_group_vault_account",
                items = listOf(
                    TopNavSubItem(
                        label = "Vault & Security",
                        icon = Icons.Filled.AccountBalanceWallet,
                        selected = isVaultActive,
                        tag = "dropdown_tab_vault",
                        onClick = onSelectVault
                    ),
                    TopNavSubItem(
                        label = "Exchange API Keys",
                        icon = Icons.Filled.Key,
                        selected = false,
                        tag = "dropdown_tab_exchange_config",
                        onClick = onOpenExchangeConfig
                    ),
                    TopNavSubItem(
                        label = "Membership & Billing",
                        icon = Icons.Filled.WorkspacePremium,
                        selected = false,
                        tag = "dropdown_tab_membership_billing",
                        onClick = onOpenMembership
                    ),
                    TopNavSubItem(
                        label = "Welcome & Sign In",
                        icon = Icons.AutoMirrored.Filled.Login,
                        selected = false,
                        tag = "dropdown_tab_welcome_signin",
                        onClick = onOpenWelcome
                    ),
                    TopNavSubItem(
                        label = "Support & Help",
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        selected = false,
                        tag = "dropdown_tab_help",
                        onClick = onOpenHelp
                    )
                )
            )
        )
    }

    val activeGroup = remember(sections) {
        sections.firstOrNull { section -> section.items.any { it.selected } }?.group
    }
    var expandedGroup by remember { mutableStateOf<TopNavMenuGroup?>(activeGroup) }

    LaunchedEffect(expanded) {
        if (expanded) {
            expandedGroup = activeGroup ?: TopNavMenuGroup.TRADE_BOT
        }
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier
            .widthIn(min = 264.dp, max = 304.dp)
            .background(LgColors.PanelSlate)
            .border(1.5.dp, LgColors.Gold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
    ) {
        // Compact header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NAVIGATION HUBS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = LgColors.Gold
            )
            Text(
                text = "TAP TO EXPAND",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = LgColors.InkMuted
            )
        }

        HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.28f))

        sections.forEachIndexed { index, section ->
            val hasSelectedChild = section.items.any { it.selected }
            val isGroupOpen = expandedGroup == section.group
            val chevronRotation by animateFloatAsState(
                targetValue = if (isGroupOpen) 180f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "dropdown_group_chevron_${section.group.name}"
            )

            // Main collapsible category row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(
                        when {
                            isGroupOpen -> LgColors.ElevatedSlate.copy(alpha = 0.92f)
                            hasSelectedChild -> LgColors.Turquoise.copy(alpha = 0.08f)
                            else -> Color.Transparent
                        }
                    )
                    .clickable {
                        expandedGroup = if (isGroupOpen) null else section.group
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag(section.tag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = if (hasSelectedChild || isGroupOpen) LgColors.Gold else LgColors.Turquoise,
                    modifier = Modifier.size(19.dp)
                )

                Text(
                    text = section.title,
                    style = DropdownTabTextStyle,
                    color = if (hasSelectedChild || isGroupOpen) LgColors.Gold else LgColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (hasSelectedChild) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(LgColors.Turquoise)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isGroupOpen) LgColors.Gold.copy(alpha = 0.16f)
                            else LgColors.ObsidianBg.copy(alpha = 0.72f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isGroupOpen) LgColors.Gold.copy(alpha = 0.45f)
                            else LgColors.Turquoise.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${section.items.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isGroupOpen) LgColors.Gold else LgColors.InkMuted
                    )
                }

                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (isGroupOpen) "Collapse ${section.title}" else "Expand ${section.title}",
                    tint = if (isGroupOpen) LgColors.Gold else LgColors.InkMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }

            // Smaller indented sub-tabs under the expanded main tab
            AnimatedVisibility(
                visible = isGroupOpen,
                enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(140)),
                exit = shrinkVertically(animationSpec = tween(150)) + fadeOut(animationSpec = tween(110))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LgColors.ObsidianBg.copy(alpha = 0.55f))
                        .padding(top = 2.dp, bottom = 6.dp)
                ) {
                    section.items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(
                                    if (item.selected) LgColors.Turquoise.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onDismissRequest()
                                    item.onClick()
                                }
                                .padding(start = 22.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
                                .testTag(item.tag),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (item.selected) LgColors.Gold
                                        else LgColors.Turquoise.copy(alpha = 0.30f)
                                    )
                            )

                            if (item.brandLogo != null) {
                                PartnerBrandLogo(
                                    brand = item.brandLogo,
                                    size = 18.dp
                                )
                            } else {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (item.selected) LgColors.Gold else LgColors.Turquoise.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.5.sp,
                                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (item.selected) LgColors.Gold else LgColors.InkPrimary.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (item.selected) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LgColors.Turquoise
                                )
                            }
                        }
                    }
                }
            }

            if (index < sections.lastIndex) {
                HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.16f))
            }
        }
    }
}
