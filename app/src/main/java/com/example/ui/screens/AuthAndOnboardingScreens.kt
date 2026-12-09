package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GoogleSignInButton
import com.example.model.CurrencyCode
import com.example.model.EducationCategory
import com.example.model.SupportedLanguage
import com.example.model.UserType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = "JT AI Brand",
                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "JT AI",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Learn Smarter. Understand Better. Achieve More.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(18.dp))

            Image(
                painter = painterResource(id = R.drawable.img_auth_illustration),
                contentDescription = "JT AI lifelong learning portal",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Built for Every Stage of Education",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Early Childhood", "Primary 1–6", "JSS 1–3", "SS 1–3 / WAEC / JAMB",
                            "University & Polytechnic", "Postgraduate & PhD", "Vocational", "Lifelong"
                        ).forEach { badge ->
                            AssistChip(
                                onClick = {},
                                label = { Text(badge, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Includes 7-day full AI trial, then permanent free access to your uploaded books & notes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))

                    GoogleSignInButton(
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = { errorMessage = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    initialEmail: String,
    onComplete: (
        displayName: String,
        userType: String,
        educationCategory: String,
        classOrQualification: String,
        institution: String?,
        subjects: List<String>,
        preferredLanguage: String,
        learningGoals: String?,
        preferredCurrency: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var displayName by remember { mutableStateOf(initialName.ifBlank { "JT AI Learner" }) }
    var selectedUserType by remember { mutableStateOf(UserType.STUDENT) }
    var selectedCategory by remember { mutableStateOf(EducationCategory.SENIOR_SECONDARY) }
    var classOrQualification by remember { mutableStateOf(EducationCategory.SENIOR_SECONDARY.presets.first()) }
    var institution by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf(SupportedLanguage.ENGLISH.label) }
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.NGN) }
    var learningGoals by remember { mutableStateOf("") }
    var customSubject by remember { mutableStateOf("") }
    val selectedSubjects = remember { mutableStateListOf("Mathematics", "English", "Science") }

    val availableSubjects = listOf(
        "Mathematics", "English", "Basic Science", "Physics", "Chemistry", "Biology",
        "Literature", "Economics", "Accounting", "Government", "Computer Science",
        "Research Methods", "History", "Geography", "Languages"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Personalize Your JT AI Profile",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Signed in as $initialEmail. Tell JT AI your role and educational level so explanations, quizzes, and lesson plans adapt automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Text("1. I am using JT AI as a:", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UserType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedUserType == type,
                        onClick = { selectedUserType = type },
                        label = { Text(type.label) }
                    )
                }
            }

            Text("2. Select Educational Category:", style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EducationCategory.entries.forEach { cat ->
                    val isSelected = selectedCategory == cat
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedCategory = cat
                                classOrQualification = cat.presets.first()
                            },
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(cat.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            Text("3. Class, Level or Qualification:", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedCategory.presets.forEach { preset ->
                    FilterChip(
                        selected = classOrQualification == preset,
                        onClick = { classOrQualification = preset },
                        label = { Text(preset) }
                    )
                }
            }
            OutlinedTextField(
                value = classOrQualification,
                onValueChange = { classOrQualification = it },
                label = { Text("Current Class / Level / Programme") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("School / University / Institution (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("4. Subjects or Areas of Interest:", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                availableSubjects.forEach { subj ->
                    val active = subj in selectedSubjects
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active && selectedSubjects.size > 1) selectedSubjects.remove(subj)
                            else if (!active && selectedSubjects.size < 15) selectedSubjects.add(subj)
                        },
                        label = { Text(subj) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customSubject,
                    onValueChange = { customSubject = it },
                    label = { Text("Add custom subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val trimmed = customSubject.trim()
                        if (trimmed.isNotEmpty() && trimmed !in selectedSubjects && selectedSubjects.size < 15) {
                            selectedSubjects.add(trimmed)
                            customSubject = ""
                        }
                    }
                ) { Text("Add") }
            }

            Text("5. Preferred Language & Currency:", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportedLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang.label,
                        onClick = { selectedLanguage = lang.label },
                        label = { Text(lang.label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CurrencyCode.entries.forEach { cur ->
                    FilterChip(
                        selected = selectedCurrency == cur,
                        onClick = { selectedCurrency = cur },
                        label = { Text(cur.displayName) }
                    )
                }
            }

            OutlinedTextField(
                value = learningGoals,
                onValueChange = { learningGoals = it },
                label = { Text("Learning Goals (e.g., Ace JAMB, Master Calculus, Teach SS2)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onComplete(
                        displayName,
                        selectedUserType.name,
                        selectedCategory.name,
                        classOrQualification,
                        institution.takeIf { it.isNotBlank() },
                        selectedSubjects.toList(),
                        selectedLanguage,
                        learningGoals.takeIf { it.isNotBlank() },
                        selectedCurrency.name
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_onboarding_button")
            ) {
                Text("Start 7-Day Free Trial")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
