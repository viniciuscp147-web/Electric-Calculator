package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Identidade visual do Eletric Calculator — mesma da versão web:
 * laranja queimado (#C2410C) como cor primária sobre fundos slate
 * (claro #F8FAFC / escuro #0F172A), com azul céu como cor secundária.
 */

// Marca
val CopperPrimary = Color(0xFFC2410C) // laranja primário (web)
val CopperPrimaryVariant = Color(0xFF9A3412)
val CopperSecondary = Color(0xFF0284C7)
val CopperSecondaryDark = Color(0xFF0369A1)
val CopperAccent = Color(0xFFF59E0B)

// Tema escuro (slate)
val DarkBackground = Color(0xFF0F172A)
val DarkSurface = Color(0xFF1E293B)
val DarkSurfaceVariant = Color(0xFF334155)
val DarkOnBackground = Color(0xFFF8FAFC)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFFCBD5E1)
val DarkPrimary = Color(0xFFFB923C) // laranja mais claro p/ contraste no escuro
val DarkOnPrimary = Color(0xFF431407)
val DarkPrimaryContainer = Color(0xFF7C2D12)
val DarkOnPrimaryContainer = Color(0xFFFFEDD5)
val DarkSecondary = Color(0xFF38BDF8)
val DarkOnSecondary = Color(0xFF082F49)
val DarkSecondaryContainer = Color(0xFF075985)
val DarkOnSecondaryContainer = Color(0xFFE0F2FE)
val DarkTertiary = Color(0xFFFBBF24)
val DarkOnTertiary = Color(0xFF451A03)
val DarkError = Color(0xFFFCA5A5)
val DarkOnError = Color(0xFF450A0A)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFEE2E2)
val DarkOutline = Color(0xFF64748B)
val DarkOutlineVariant = Color(0xFF475569)

// Tema claro (slate)
val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF1E293B)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightPrimary = CopperPrimary
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFFFEDD5)
val LightOnPrimaryContainer = Color(0xFF7C2D12)
val LightSecondary = CopperSecondary
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE0F2FE)
val LightOnSecondaryContainer = Color(0xFF075985)
val LightTertiary = Color(0xFFB45309)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightError = Color(0xFFB91C1C)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)
val LightOutline = Color(0xFF94A3B8)
val LightOutlineVariant = Color(0xFFCBD5E1)

// Status de conformidade (NBR 5410) — legíveis nos dois temas
val StatusCompliant = Color(0xFF16A34A)
val StatusWarning = Color(0xFFD97706)
val StatusNonCompliant = Color(0xFFDC2626)

// Roxo = os dois problemas juntos (não aguenta a corrente E queda > 4%)
val StatusBothProblems = Color(0xFF7C3AED)
val StatusBothProblemsOn = Color(0xFFFFFFFF)
val StatusBothProblemsContainerLight = Color(0xFFEDE9FE)
val StatusBothProblemsOnContainerLight = Color(0xFF4C1D95)
val StatusBothProblemsContainerDark = Color(0xFF4C1D95)
val StatusBothProblemsOnContainerDark = Color(0xFFEDE9FE)
val StatusBothProblemsBorderDark = Color(0xFFA78BFA)

// Cores funcionais dos condutores (NBR 5410)
val CableBlue = Color(0xFF2563EB)     // Neutro
val CableBlack = Color(0xFF1E293B)    // Fase
val CableRed = Color(0xFFDC2626)      // Fase
val CableGreen = Color(0xFF16A34A)    // Terra / Proteção
val CableWhite = Color(0xFFE2E8F0)    // Retorno / Fase
val CableYellow = Color(0xFFEAB308)   // Retorno / Fase
