package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOutFromMomentum
import com.example.data.MomentumAiService
import com.example.data.MomentumRepository
import com.example.data.UiState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateGoalScreen
import com.example.ui.screens.GoalDetailScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.MomentumTheme
import com.example.viewmodel.MomentumViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TODAY("Today", Icons.Filled.Today, Icons.Outlined.Today, "nav_today"),
    GOALS("Goals", Icons.Filled.Flag, Icons.Outlined.Flag, "nav_goals"),
    LEADERBOARD("Ranks", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_leaderboard"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

private sealed interface AppDestination {
    data object Home : AppDestination
    data object CreateGoal : AppDestination
    data object Settings : AppDestination
    data class GoalDetail(val goalId: String) : AppDestination
}

@Composable
fun MomentumAppRoot(
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    AnimatedContent(
        targetState = user,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInHorizontally { it / 18 }) togetherWith
                (fadeOut(tween(160)) + slideOutHorizontally { -it / 18 })
        },
        label = "authentication_state"
    ) { targetUser ->
        if (targetUser == null) {
            MomentumTheme(darkTheme = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AuthScreen(onAuthSuccess = {})
                }
            }
        } else {
            key(targetUser.uid) {
                MomentumAuthenticatedFlow(user = targetUser)
            }
        }
    }
}

@Composable
private fun MomentumAuthenticatedFlow(
    user: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MomentumViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MomentumViewModel(
                    repository = MomentumRepository(db),
                    aiService = MomentumAiService(),
                    currentUserId = user.uid
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val goalsState by viewModel.goalsState.collectAsStateWithLifecycle()
    val suggestionsState by viewModel.dailySuggestionsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val aiBreakdownState by viewModel.aiBreakdownState.collectAsStateWithLifecycle()
    val aiSuggestionsLoading by viewModel.aiSuggestionsLoading.collectAsStateWithLifecycle()
    val aiSuggestionsError by viewModel.aiSuggestionsError.collectAsStateWithLifecycle()
    val splittingStepId by viewModel.subBreakdownStepId.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val darkTheme = (profileState as? UiState.Success)?.data?.darkMode ?: false

    MomentumTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when (val pState = profileState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorBannerCard(
                            message = pState.message,
                            onRetry = {
                                signOutFromMomentum(credentialManager, scope)
                            }
                        )
                    }
                }
                is UiState.Success -> {
                    val profile = pState.data
                    if (profile == null || profile.interests.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            OnboardingScreen(
                                initialDisplayName = user.displayName.orEmpty(),
                                isSaving = isSaving,
                                onComplete = { chosenName, chosenInterests ->
                                    viewModel.completeOnboarding(
                                        displayName = chosenName,
                                        photoUrl = user.photoUrl?.toString(),
                                        interests = chosenInterests
                                    )
                                }
                            )
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 150.dp)
                            )
                        }
                    } else {
                        var selectedTab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
                        var showCreateGoal by rememberSaveable { mutableStateOf(false) }
                        var showSettings by rememberSaveable { mutableStateOf(false) }
                        var activeGoalId by rememberSaveable { mutableStateOf<String?>(null) }

                        val goalsList = (goalsState as? UiState.Success)?.data ?: emptyList()
                        val selectedGoal = activeGoalId?.let { id ->
                            goalsList.firstOrNull { it.id == id }
                        }
                        val destination = when {
                            showCreateGoal -> AppDestination.CreateGoal
                            selectedGoal != null -> AppDestination.GoalDetail(selectedGoal.id)
                            showSettings -> AppDestination.Settings
                            else -> AppDestination.Home
                        }

                        AnimatedContent(
                            targetState = destination,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInHorizontally { it / 18 }) togetherWith
                                    (fadeOut(tween(160)) + slideOutHorizontally { -it / 18 })
                            },
                            label = "app_destination"
                        ) { targetDestination ->
                            when (targetDestination) {
                                AppDestination.CreateGoal -> CreateGoalScreen(
                                    userInterests = profile.interests,
                                    aiBreakdownState = aiBreakdownState,
                                    isSaving = isSaving,
                                    onRequestAiBreakdown = viewModel::requestGoalBreakdown,
                                    onClearAiState = viewModel::clearAiBreakdownState,
                                    onSaveGoal = { title, desc, interest, steps ->
                                        viewModel.createGoal(
                                            title = title,
                                            description = desc,
                                            interest = interest,
                                            targetDate = null,
                                            steps = steps,
                                            onCreated = { createdId ->
                                                showCreateGoal = false
                                                activeGoalId = createdId
                                                selectedTab = MainTab.GOALS
                                            }
                                        )
                                    },
                                    onBack = { showCreateGoal = false }
                                )
                                AppDestination.Settings -> SettingsScreen(
                                    profile = profile,
                                    onToggleDarkMode = viewModel::toggleDarkMode,
                                    onSignOut = {
                                        signOutFromMomentum(credentialManager, scope)
                                    },
                                    onBack = { showSettings = false }
                                )
                                is AppDestination.GoalDetail -> {
                                    val goal = goalsList.firstOrNull { it.id == targetDestination.goalId }
                                    if (goal != null) {
                                        GoalDetailScreen(
                                            goal = goal,
                                            splittingStepId = splittingStepId,
                                            onToggleStep = { stepId -> viewModel.toggleStep(goal, stepId) },
                                            onUpdateSteps = { steps -> viewModel.updateGoalSteps(goal, steps) },
                                            onSplitStepWithAi = { step -> viewModel.splitStepWithAi(goal, step) },
                                            onDeleteGoal = {
                                                viewModel.deleteGoal(goal.id) {
                                                    activeGoalId = null
                                                }
                                            },
                                            onBack = { activeGoalId = null }
                                        )
                                    }
                                }
                                AppDestination.Home -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val useNavRail = maxWidth >= 600.dp

                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                                    containerColor = MaterialTheme.colorScheme.background,
                                    bottomBar = {
                                        if (!useNavRail) {
                                            NavigationBar(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 0.dp
                                            ) {
                                                MainTab.entries.forEach { tab ->
                                                    val isSelected = selectedTab == tab
                                                    NavigationBarItem(
                                                        selected = isSelected,
                                                        onClick = { selectedTab = tab },
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        },
                                                        label = { Text(tab.label) },
                                                        colors = NavigationBarItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        ),
                                                        modifier = Modifier.testTag(tab.testTag)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                        if (useNavRail) {
                                            NavigationRail(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier.fillMaxHeight()
                                            ) {
                                                MainTab.entries.forEach { tab ->
                                                    val isSelected = selectedTab == tab
                                                    NavigationRailItem(
                                                        selected = isSelected,
                                                        onClick = { selectedTab = tab },
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        },
                                                        label = { Text(tab.label) },
                                                        colors = NavigationRailItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        ),
                                                        modifier = Modifier.testTag(tab.testTag)
                                                    )
                                                }
                                            }
                                        }

                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            AnimatedContent(
                                                targetState = selectedTab,
                                                transitionSpec = {
                                                    (fadeIn(tween(180)) + slideInHorizontally { it / 24 }) togetherWith
                                                        (fadeOut(tween(140)) + slideOutHorizontally { -it / 24 })
                                                },
                                                label = "main_tab"
                                            ) { targetTab ->
                                            when (targetTab) {
                                                MainTab.TODAY -> TodayScreen(
                                                    profile = profile,
                                                    goalsState = goalsState,
                                                    suggestionsState = suggestionsState,
                                                    aiSuggestionsLoading = aiSuggestionsLoading,
                                                    aiSuggestionsError = aiSuggestionsError,
                                                    onEnsureSuggestions = viewModel::ensureDailySuggestionsLoaded,
                                                    onRefreshSuggestions = { viewModel.refreshDailySuggestions() },
                                                    onAcceptSuggestionAsGoal = viewModel::acceptSuggestionAsGoal,
                                                    onAttachSuggestionToGoal = viewModel::attachSuggestionToGoal,
                                                    onDismissSuggestion = viewModel::dismissSuggestion,
                                                    onToggleStep = viewModel::toggleStep,
                                                    onOpenGoal = { id -> activeGoalId = id },
                                                    onCreateGoalClick = { showCreateGoal = true }
                                                )
                                                MainTab.GOALS -> GoalsScreen(
                                                    profile = profile,
                                                    goalsState = goalsState,
                                                    onOpenGoal = { id -> activeGoalId = id },
                                                    onCreateGoalClick = { showCreateGoal = true }
                                                )
                                                MainTab.LEADERBOARD -> LeaderboardScreen(
                                                    currentUserId = user.uid,
                                                    leaderboardState = leaderboardState
                                                )
                                                MainTab.PROFILE -> ProfileScreen(
                                                    profile = profile,
                                                    isSaving = isSaving,
                                                    onUpdateInterests = viewModel::updateInterests,
                                                    onOpenSettings = { showSettings = true }
                                                )
                                            }
                                            }
                                        }
                                    }
                                }
                            }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
