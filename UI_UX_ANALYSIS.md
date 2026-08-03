# ANÁLISIS UI/UX — NEXUS APP

## 1. VISIÓN GENERAL

Asistente de voz flotante estilo "Jarvis". La app se despliega como un **overlay** sobre cualquier aplicación, accesible mediante un orbe flotante. También tiene una actividad principal con el orbe en grande.

### Flujo de navegación

```
MainActivity (Splash/Home)
  → Slide "COMENZAR"
  → LoginActivity (Onboarding de permisos)
      → WelcomeStep
      → MicStep
      → OverlayAccessStep
      → OptionalPermissionsStep
  → finish()
  → JarActivity (Actividad principal con bottom nav)
      → MainScreen (Home con orbe grande + botón mic)
      → ExploreScreen (funciones disponibles)
      → HistoryScreen (historial de interacciones)
      → SettingsScreen (configuración)
```

En paralelo corre:
- **JarvisOverlayService** — servicio foreground que muestra un overlay flotante con `JarvisOverlayContent`
- **MyAccessibilityService** — servicio de accesibilidad para automatizar acciones
- **JarvisNotificationListener** — lee notificaciones

---

## 2. PANTALLAS (Screens)

### 2.1 MainActivity / MainComposeScreen
**Archivo:** `MainActivity.kt`
**Propósito:** Pantalla de bienvenida / splash con el orbe grande animado
**Composables:**
- `MainComposeScreen(energy, sliderKey)` — layout completo
- `JarvisOrb` — orbe 3D grande (490dp) con animación infinita de energía
- `Text("NEXUS")` — título grande, letra espaciada
- `Text("Tu asistente de voz inteligente")` — subtítulo
- `SlideToActView` — slider estilo iOS "deslizar para comenzar" (vista Android nativa)
**UX Flow:** Al deslizar → `LoginActivity`
**Colores:** `nexusColors.textPrimary`, `nexusColors.textSecondary`
**Animaciones:** fade-in inicial (1500ms), pulso de energía infinito, slider con glow rotatorio neón
**Problemas detectados:**
- Código comentado con `ThinkingOrbs` (alternativa no usada)
- Slider usa colores hardcodeados `Color.parseColor("#334DEEE9")` dependiendo del tema
- Glow rotatorio comentado al final

### 2.2 LoginScreen (Onboarding de permisos)
**Archivo:** `PassUi.kt`
**Propósito:** Guía al usuario por 4 pasos para conceder permisos esenciales
**Steps:**
1. **WelcomeStep** — Bienvenida, tarjeta con 3 features (voz, flotante, Gemini AI), botón "Comenzar"
2. **MicStep** — Permiso de micrófono, icono grande, botón "Activar micrófono" / "Concedido" + "Continuar"
3. **OverlayAccessStep** — 2 toggles: Superposición + Accesibilidad, con botón "Continuar" y "Saltar"
4. **OptionalPermissionsStep** — 5 toggles: Notificaciones, Contactos, Teléfono, Cámara, Ubicación
**Componentes:**
- `StepIndicator` — texto "Paso X de 3"
- `FeatureRow(icon, title, desc)` — icono circular + 2 líneas de texto
- `PermToggle(icon, title, desc, isGranted, onClick)` — Card clickeable con checkmark circular
**UX Flow:** Al terminar → `JarActivity`
**Background:** `AmbientGlowView` — 2 radial gradients (cyan + violeta) con blur

### 2.3 JarActivity (Main Navigation)
**Archivo:** Probablemente en activity/JarActivity.kt
**Propósito:** Actividad principal con bottom navigation (Home, Explore, History, Settings)
**UX Flow:** Contiene `MainScreen` que renderiza la screen activa

### 2.4 MainScreen (Home)
**Archivo:** `screens/MainScreen.kt`
**Propósito:** Pantalla principal con el orbe, botón de mic, estado del asistente, chips de sugerencias
**Composables:**
- `MainScreen(vm, onMicClick, onStopListening)` — orquestador
- `HomeContent(...)` — contenido principal
- `SuggestionChip(text, nexusColors)` — chips de sugerencias redondeados
- `PulseWave(modifier, color)` — onda pulsante en Canvas
- `MovingGlowLine(isSystemActive)` — línea de glow animada
- `NavigationButton(icon, isActive, onClick)` — botón de navegación con glow activo
**UX Flow:**
- IDLE → muestra orbe + "Toque el micrófono" + sugerencias
- LISTENING → animación de escucha + "Escuchando..."
- THINKING → orbe animado + "Pensando..."
- SPEAKING → onda de voz + "Hablando..."
**Animaciones claves:**
- `AnimatedContent` con fade para estado del asistente
- `animateFloatAsState` para transiciones suaves
- `PulseWave` — círculos expansivos
- `MovingGlowLine` — glow que se mueve horizontalmente
- `drawBehind` con `Brush.radialGradient` para botones activos

### 2.5 ExploreScreen
**Archivo:** `screens/ExploreScreen.kt`
**Propósito:** Muestra 8 funcionalidades que el usuario puede explorar
**Items:** Llamadas, Mensajes, Música, Ubicación, Cámara, Alarma, Web, Traducción
**UX Flow:** Cada card al tocarla verifica permiso → muestra diálogo de rationale → lanza permiso
**Componentes:**
- `ExploreCard(item, nexusColors, context)` — Card con icono + título + descripción
- AlertDialog para rationale de permisos
**Patrón:** LazyColumn vertical con Cards

### 2.6 HistoryScreen
**Archivo:** `screens/HistoryScreen.kt`
**Propósito:** Historial de interacciones previas
**UX Flow:** 
- Con datos → lista de `HistoryCard`
- Vacío → `EmptyHistory` con icono + "No hay historial aún"
**Componentes:**
- `HistoryCard(item, nexusColors)` — Card con título, descripción, fecha
- `EmptyHistory(nexusColors)` — estado vacío con icono grande

### 2.7 SettingsScreen
**Archivo:** `screens/SettingsScreen.kt`
**Propósito:** Configuración completa de la app
**Secciones:**
1. **Permisos esenciales** — 8 items (Mic, Overlay, Accesibilidad, Notificaciones, Contactos, Teléfono, Cámara, Ubicación) con estado granted/pending animado
2. **Configuración del asistente** — Slider de sensibilidad, selector de idioma, toggle "Siempre escuchando"
3. **Apariencia** — Toggle tema oscuro/claro (2 chips), control de tamaño del orbe (slider)
4. **Datos y privacidad** — "Eliminar historial" (con confirmación), "Exportar datos"
**Componentes (16 sub-composables):**
- `HeaderBar`, `SectionTitle`, `PermissionCard`, `PermissionItem`, `AssistantConfigCard`, `SensitivitySlider`, `LanguageSelector`, `AlwaysListeningToggle`, `AppearanceCard`, `ThemeToggle`, `ThemeChip`, `OrbSizeControl`, `DataPrivacyCard`, `DataPrivacyItem`, `Footer`
**UX Flow:** Scroll vertical con cards agrupadas por sección

### 2.8 ConversationScreen (variant)
**Archivo:** `screens/ConversationScreen.kt`
**Propósito:** Versión simplificada del chat dentro del overlay
**Composables:** `ConversationViewInsideOverlay`, `NexusUnifiedBottomBar`
**Nota:** Hay 2 versiones — esta (más simple, sin DB) y la de `BarraOverlayUi.kt` (con DB)

---

## 3. OVERLAY SYSTEM (Sistema Overlay Flotante)

### 3.1 BarraOverlayUi.kt (~1978 líneas)
**Archivo más grande y complejo de la app**

**Componentes principales:**
| Composable | Línea | Propósito |
|---|---|---|
| `MusicRecognitionPanel` | 152 | Panel de reconocimiento musical activo |
| `MusicResultCard` | 235 | Resultado de música identificada |
| `ProcessingStepsList` | 406 | Lista de pasos de procesamiento con dots animados |
| `TranscripcionAnimada` | 537 | Texto que se transcribe letra por letra |
| `JarvisOverlayContent` | 602 | **Composable principal del overlay** — orquestador de todo |
| `UnifiedNexusBottomBar` | 774 | **Barra inferior unificada** con orbe, mic, estado, botones |
| `ConversationViewInsideOverlay` | 1047 | Vista de chat con base de datos |
| `ChatBubbleStyled` | 1241 | Burbuja de chat con diseño Nexus |
| `TypingIndicatorStyled` | 1294 | Indicador "escribiendo..." con dots animados |
| `ChatBubble` | 1342 | Burbuja simple |
| `SuggestionChip` | 1369 | Chip de sugerencia clickeable |
| `TypingIndicator` | 1383 | 3 dots que parpadean |
| `BottomInputBar` | 1410 | Input + botón enviar |
| `ResultsPanel` | 1458 | Panel de resultados (música, WhatsApp, HTML) |
| `NetworkImage` | 1625 | Carga imagen desde URL |
| `SourceChip` | 1655 | Chip de fuente (Spotify, YouTube, etc.) |
| `VoiceWaveCompose` | 1682 | Onda de voz animada (simplificada) |
| `HtmlText` | 1829 | Renderiza HTML en WebView |

### 3.2 Estados del Overlay
El overlay tiene múltiples estados manejados por `JarvisOverlayUiState`:
- `showPanel` — panel visible/oculto
- `showConversation` — modo conversación activo
- `showMusicResult` — resultado musical visible
- `showWhatsappPreview` — preview WhatsApp visible
- `jarvisState` — IDLE / LISTENING / THINKING / SPEAKING
- `transcriptionText` — texto que se está transcribiendo
- `listeningBarEnergy` — energía de la barra de escucha

### 3.3 UnifiedNexusBottomBar
**La barra inferior unificada** que se muestra en el overlay. Contiene:
1. **JarvisOrb** pequeño — el orbe 3D animado
2. **Energy bar** — barra de energía animada (estilo ecualizador)
3. **Texto de estado** — "Escuchando...", "Pensando...", etc.
4. **Botón de mic** — circular, pulsea cuando escucha
5. **Botón de pausa/cerrar**
6. **Input de texto** — aparece en modo conversación

---

## 4. SISTEMA DE ORB (JarvisOrb + ThinkingOrbs)

### 4.1 JarvisOrb (`JarvisOrb.kt`)
- Orbe 3D principal con Canvas nativo
- **Componentes visuales:**
  - `drawDotSphere` — esfera de puntos girando (modo ribbon)
  - `drawAtomStructure` — estructura de átomo/rombo 3D con electrones orbitando
  - `drawParticles` — partículas exteriores
- **Animación:** Rotación continua vía `LaunchedEffect` + `withFrameMillis`
- **Parámetros:** `energy`, `showLightCore`, `showParticles`, `expansionProgress`

### 4.2 ThinkingOrbs (`orbs/ThinkingOrbs.kt`)
- Sistema de orbes alternativo con modos de animación
- **Modos:** WORKING, SEARCHING, SOLVING, LISTENING, COMPOSING, SHAPING
- **6 modos de dibujo:** OrbitsMode, GlobeMode, RubiMode, WaveMode, RibbonMode, MorphMode
- **Config:** velocidad, tamaño, dot scale, pausa
- **Soporte:** tema auto/dark/light

### 4.3 Orbs System (`orbs/`)
- `OrbCore.kt` — matemáticas 3D: proyección, distribución Fibonacci, hash, paint
- `OrbProfiles.kt` — configuraciones base para cada modo
- `OrbTypes.kt` — tipos: Dot, ModeOpts, OrbState, OrbTheme, ModeDraw
- `OrbRegistry.kt` — mapea estados a modos de dibujo
- 6 archivos de modos en `orbs/modes/`

---

## 5. SISTEMA DE TEMA (Theme)

### 5.1 NexusColors (`theme/Color.kt`)
**32 propiedades de color**, 2 instancias (Dark / Light):

| Propiedad | Dark | Light |
|-----------|------|-------|
| `background` | #0A0E27 | #F5F5F5 |
| `surface` | #1A1F3A | #FFFFFF |
| `surfaceVariant` | #1AFFFFFF | #E8F4F8 |
| `textPrimary` | #FFFFFF | #1A1A1A |
| `textSecondary` | #B3FFFFFF | #666666 |
| `textTertiary` | #80FFFFFF | #999999 |
| `accentCyan` | #4DEEE9 | #0095D4 |
| `accentRed` | #E53935 | #E53935 |
| `orbGlow` | #4DEEE9 | #0095D4 |
| `success` | #86F898 | #00722F |
| `chipBg` | #2C2C3A | #E8E8F0 |
| `chipBorder` | #3A3A50 | #D0D0E0 |
| `bubbleUser` | #2A2A3A | #E8E8F0 |
| `bubbleAssistant` | #3A3A50 | #F0F0F8 |
| `divider` | #1AFFFFFF | #1A000000 |
| `settingsCardBg` | #1A1F3A | #FFFFFF |
| `textOnPrimary` | #FFFFFF | #FFFFFF |

### 5.2 MaterialTheme (`theme/Theme.kt`)
- `NexusTheme(darkTheme, content)` — provee `LocalNexusColors` + `MaterialTheme`
- `LightColorScheme` / `DarkColorScheme` — colores Material3
- `ThemeStateManager.isDarkTheme` — controla el tema global

### 5.3 Tipografía
**No existe** archivo `Type.kt` — la app usa `MaterialTheme.typography` por defecto

---

## 6. COMPONENTES COMPARTIDOS (Shared Components)

### 6.1 Botones
| Componente | Archivo | Estilo |
|---|---|---|
| `SuggestionChip` | MainScreen.kt, BarraOverlayUi.kt | Bordes redondeados, chipBg, chipBorder |
| `NavigationButton` | MainScreen.kt | Circular, glow radial cuando activo |
| `PermToggle` | PassUi.kt | Card con icono + checkmark |
| `PlatformButton` | MusicResultCard.kt | Botón coloreado por plataforma |
| `IconButton` | BarraOverlayUi.kt | Botón circular genérico |

### 6.2 Cards
| Componente | Archivo | Estilo |
|---|---|---|
| `FeatureRow` | PassUi.kt | Icono circular + 2 líneas texto |
| `ExploreCard` | ExploreScreen.kt | Card con icono + texto |
| `HistoryCard` | HistoryScreen.kt | Card con info de historial |
| `PermissionItem` | SettingsScreen.kt | Icono + título + switch |

### 6.3 Indicadores
| Componente | Archivo | Propósito |
|---|---|---|
| `TypingIndicator` | BarraOverlayUi.kt | 3 dots que parpadean |
| `TypingIndicatorStyled` | BarraOverlayUi.kt | Dots con ícono ◆ |
| `ProcessingStepsList` | BarraOverlayUi.kt | Steps con dots circulares |
| `PulseWave` | MainScreen.kt | Onda expansiva animada |
| `MovingGlowLine` | MainScreen.kt | Línea de glow horizontal |
| `VoiceWaveCompose` | VoiceWaveCompose.kt | Barras de ecualizador |

### 6.4 Burbujas de Chat
| Componente | Archivo | Estilo |
|---|---|---|
| `ChatBubble` | BarraOverlayUi.kt | Simple, user/assistant |
| `ChatBubbleStyled` | BarraOverlayUi.kt | Styled con bordes asimétricos |

---

## 7. ANIMACIONES

| Animación | Archivo | Técnica |
|---|---|---|
| Pulse de energía infinito | MainActivity.kt | `infiniteRepeatable` + `tween(3000)` |
| Fade-in inicial | MainActivity.kt | `Animatable` + `animateTo(1500ms)` |
| Glow rotatorio neón | MainActivity.kt | `SweepGradient` + rotación (comentado) |
| Rotación del orbe 3D | JarvisOrb.kt | `LaunchedEffect` + `withFrameMillis` |
| Transición de estado | MainScreen.kt | `AnimatedContent` con fade |
| Escala de botones | MainScreen.kt | `animateFloatAsState` |
| Pulse del micrófono activo | MainScreen.kt | `infiniteRepeatable` |
| Onda de voz | VoiceWaveCompose.kt | `infiniteRepeatable` + Canvas |
| Dots de typing | BarraOverlayUi.kt | `infiniteRepeatable` + alpha |
| Transcription typewriter | BarraOverlayUi.kt | `LaunchedEffect` con delay por carácter |
| Expansión de panel | BarraOverlayUi.kt | `AnimatedVisibility` |
| Transición de icono de estado | SettingsScreen.kt | `animateColorAsState` |
| 6 modos de orbe | orbs/modes/ | `withFrameMillis` + proyección 3D |

---

## 8. UX PATTERNS (Patrones de Experiencia)

1. **Onboarding progresivo:** Permisos solicitados en orden lógico, paso a paso
2. **Feedback visual inmediato:** Cada acción del usuario tiene respuesta visual (color, animación)
3. **Overlay no intrusivo:** El overlay flotante se puede ocultar/mostrar
4. **Modo conversación:** Chat dentro del overlay con contexto
5. **Estados claros del asistente:** IDLE → LISTENING → THINKING → SPEAKING con indicadores visuales distintos
6. **Permisos con rationale:** Cada permiso explica por qué es necesario
7. **Tema oscuro/claro:** Toda la app respeta el tema del sistema
8. **Manejo de errores silencioso:** try/catch en carga de imágenes, URLs, etc.
9. **Transcripción en tiempo real:** Muestra lo que el usuario dice mientras habla
10. **Música identificada:** Tarjeta con cover, metadata, enlaces a plataformas

---

## 9. PROBLEMAS DETECTADOS (Issues)

1. **Código duplicado:** 2 versiones de `ConversationViewInsideOverlay`, `VoiceWaveCompose`, `MusicResultCard`
2. **Código muerto:** `JarUi.kt`, `Processingsteps.kt` (completamente comentados)
3. **Missing Typography:** No hay `Type.kt` — tipografía por defecto de Material3
4. **Permisos hardcodeados en XML:** `bg_permission_card.xml`, `btn_permission_active.xml`, `permission_row_bg.xml` no respetan tema
5. **BarraOverlayUi.kt muy grande:** ~1978 líneas, difícil de mantener
6. **Falta de previews:** Muchos componentes sin `@Preview`
7. **Packages inconsistentes:** Algunos archivos en `com.example.myapplication.ui`, otros en `.ui.screens`
8. **Missing package declaration:** `MusicResultCard.kt` no tiene `package`
9. **ColorDivider eliminado pero referenciado:** `MusicResultCard.kt` (ya corregido)
10. **Slider con colores hardcodeados:** `MainActivity.kt` línea 183-184
11. **NexusColors.textOnPrimary = White en ambos temas:** no cambia con el tema realmente
12. **No hay tipografía personalizada:** todo usa defaults de Material3

---

## 10. ESTRUCTURA DE ARCHIVOS UI

```
ui/
├── Ambientglowview.kt        # Vista de glow background
├── BarraOverlayUi.kt          # OVERLAY PRINCIPAL (~1978 líneas)
├── JarUi.kt                   # [MUERTO] Completamente comentado
├── JarvisOrb.kt               # Orbe 3D principal
├── MusicResultCard.kt         # Tarjeta de música
├── PassUi.kt                  # Onboarding de permisos
├── Processingsteps.kt         # [MUERTO] Completamente comentado
├── revisadoui.kt              # Preview/Testing sandbox
├── VoiceWaveCompose.kt        # Onda de voz Compose
├── Voicewaveview.kt           # Onda de voz View
├── orbs/
│   ├── OrbRegistry.kt         # Registro de modos
│   ├── ThinkingOrbs.kt        # Orbes alternativos Compose
│   ├── core/
│   │   ├── OrbCore.kt         # Matemáticas 3D
│   │   ├── OrbProfiles.kt     # Configuraciones
│   │   └── OrbTypes.kt        # Tipos de datos
│   └── modes/
│       ├── GlobeMode.kt       # Modo globo terráqueo
│       ├── MorphMode.kt       # Modo morphing
│       ├── OrbitsMode.kt      # Modo órbitas
│       ├── RibbonMode.kt      # Modo cinta
│       ├── RubiMode.kt        # Modo cubo Rubik
│       └── WaveMode.kt        # Modo onda
├── screens/
│   ├── ConversationScreen.kt  # Chat simplificado
│   ├── ExploreScreen.kt       # Explorar funciones
│   ├── HistoryScreen.kt       # Historial
│   ├── MainScreen.kt          # Home principal
│   └── SettingsScreen.kt      # Configuración
└── theme/
    ├── Color.kt               # NexusColors (32 props, Dark/Light)
    └── Theme.kt               # NexusTheme + LocalNexusColors
```

---

## 11. ACTIVIDADES Y SERVICIOS

| Clase | Tipo | Propósito |
|---|---|---|
| `MainActivity` | Activity | Splash/Home con orbe grande |
| `LoginActivity` | Activity | Onboarding permisos |
| `JarActivity` | Activity | Main con bottom nav |
| `PreviewActivity` | Activity | Sandbox de prueba |
| `JarvisOverlayService` | Service | Overlay flotante (foreground) |
| `MyAccessibilityService` | Service | Accesibilidad (automatización) |
| `JarvisNotificationListener` | Service | Leer notificaciones |
| `ActivitySwitcher` | ? | ? |

---

## 12. RECOMENDACIONES PARA MEJORA (Para la otra IA)

### Prioridad Alta
1. **Dividir `BarraOverlayUi.kt`** en archivos separados por funcionalidad
2. **Crear `Type.kt`** con tipografía personalizada (tamaños, pesos, estilos)
3. **Unificar las 2 versiones** de ConversationView, VoiceWaveCompose, MusicResultCard
4. **Eliminar código muerto** (JarUi.kt, Processingsteps.kt)
5. **Agregar `@Preview`** a todos los componentes

### Prioridad Media
6. **Hacer `textOnPrimary` diferente por tema** (no siempre blanco)
7. **Reemplazar colores hardcodeados en XML drawables** por valores del tema
8. **Migrar el slider SlideToActView** a Compose nativo
9. **Mover el glow rotatorio** del código comentado a implementación activa
10. **Estandarizar tamaños de fuente** en el tema

### Prioridad Baja
11. **Agregar transiciones entre pantallas** (actualmente son instantáneas)
12. **Agregrar haptic feedback** consistente en todas las interacciones
13. **Mejorar empty states** con ilustraciones
14. **Agregrar loading skeletons** para datos de red
15. **Internacionalización** (strings resources)