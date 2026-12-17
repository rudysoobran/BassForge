package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.UnitSystem
import com.example.ui.screens.AcousticsScreen
import com.example.ui.screens.CutSheetScreen
import com.example.ui.screens.DriverScreen
import com.example.ui.screens.ModelScreen
import com.example.ui.screens.QrDownloadDialog
import com.example.ui.screens.SavedDesignsDialog
import kotlinx.coroutines.launch
import com.example.ui.theme.BassForgeTheme
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadSlate
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.AppTab
import com.example.viewmodel.CadViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      BassForgeTheme {
        BassForgeApp()
      }
    }
  }
}

private data class NavDestination(
  val tab: AppTab,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
)

private val destinations =
  listOf(
    NavDestination(AppTab.MODEL_3D, Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr),
    NavDestination(AppTab.DRIVER_TS, Icons.Rounded.Speaker, Icons.Outlined.Speaker),
    NavDestination(AppTab.ACOUSTICS, Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    NavDestination(AppTab.CUT_SHEET, Icons.Rounded.ContentCut, Icons.Outlined.ContentCut),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BassForgeApp(viewModel: CadViewModel = viewModel()) {
  val context = LocalContext.current
  LaunchedEffect(Unit) { viewModel.initStorage(context.filesDir) }

  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showQrDialog by remember { mutableStateOf(false) }
  var showSavedDialog by remember { mutableStateOf(false) }

  // Return to 3D Model tab on system back when viewing secondary tabs
  BackHandler(enabled = state.selectedTab != AppTab.MODEL_3D) {
    viewModel.selectTab(AppTab.MODEL_3D)
  }

  if (showQrDialog) {
    QrDownloadDialog(
      onDismiss = { showQrDialog = false },
      onCopied = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  if (showSavedDialog) {
    SavedDesignsDialog(
      state = state,
      viewModel = viewModel,
      onDismiss = { showSavedDialog = false },
      onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWide = maxWidth >= 700.dp

    Scaffold(
      containerColor = CadObsidian,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        CenterAlignedTopAppBar(
          colors =
            TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = CadSlate,
              titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
          title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = "BassForge CAD",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = state.driver.name,
                style = MaterialTheme.typography.labelSmall,
                color = CadCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          actions = {
            IconButton(
              onClick = { showSavedDialog = true },
              modifier = Modifier.testTag("open_saved_designs_dialog"),
            ) {
              Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = "Saved Designs File",
                tint = CadCyan,
                modifier = Modifier.size(22.dp),
              )
            }
            IconButton(
              onClick = { showQrDialog = true },
              modifier = Modifier.testTag("open_qr_dialog"),
            ) {
              Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = "APK Download QR Code",
                tint = CadCyan,
                modifier = Modifier.size(22.dp),
              )
            }
            Surface(
              onClick = viewModel::toggleUnitSystem,
              shape = MaterialTheme.shapes.small,
              color = CadPanel,
              border = BorderStroke(1.dp, CadOutline),
              modifier = Modifier.padding(end = 10.dp).testTag("toggle_unit_system"),
            ) {
              Text(
                text = if (state.unitSystem == UnitSystem.METRIC) "MM / L" else "IN / FT³",
                style = MaterialTheme.typography.labelMedium,
                color = CadCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              )
            }
          },
        )
      },
      bottomBar = {
        if (!isWide) {
          NavigationBar(
            containerColor = CadSlate,
            tonalElevation = 0.dp,
          ) {
            destinations.forEach { dest ->
              val selected = state.selectedTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                    contentDescription = dest.tab.label,
                  )
                },
                label = { Text(dest.tab.label, maxLines = 1) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = CadCyan,
                    selectedTextColor = CadCyan,
                    indicatorColor = CadCyanContainer,
                    unselectedIconColor = CadTextSecondary,
                    unselectedTextColor = CadTextSecondary,
                  ),
                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isWide) {
          NavigationRail(
            containerColor = CadSlate,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(modifier = Modifier.weight(0.15f))
            destinations.forEach { dest ->
              val selected = state.selectedTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                    contentDescription = dest.tab.label,
                  )
                },
                label = { Text(dest.tab.label) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = CadCyan,
                    selectedTextColor = CadCyan,
                    indicatorColor = CadCyanContainer,
                    unselectedIconColor = CadTextSecondary,
                    unselectedTextColor = CadTextSecondary,
                  ),
                modifier = Modifier.testTag("rail_${dest.tab.name.lowercase()}"),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
          }
        }

        when (state.selectedTab) {
          AppTab.MODEL_3D ->
            ModelScreen(
              state = state,
              viewModel = viewModel,
              isWideLayout = isWide,
              modifier = Modifier.fillMaxSize(),
            )
          AppTab.DRIVER_TS ->
            DriverScreen(
              state = state,
              viewModel = viewModel,
              modifier = Modifier.fillMaxSize(),
            )
          AppTab.ACOUSTICS ->
            AcousticsScreen(
              state = state,
              viewModel = viewModel,
              modifier = Modifier.fillMaxSize(),
            )
          AppTab.CUT_SHEET ->
            CutSheetScreen(
              state = state,
              snackbarHostState = snackbarHostState,
              modifier = Modifier.fillMaxSize(),
            )
        }
      }
    }
  }
}
