package com.vera.open.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ControllerMode(val displayName: String, val subtitle: String) {
    SIMULATED("Demo Simulator", "Built-in virtual smart home & store"),
    VERA_LUUP("Vera / Ezlo Luup", "Local MiOS HTTP API (port 3480)"),
    HOME_ASSISTANT("Home Assistant", "REST API with Long-Lived Token")
}

@Serializable
enum class AiProvider(val displayName: String, val defaultModel: String, val defaultBaseUrl: String) {
    OFFLINE_LOCAL("Vera Local AI", "intent-engine-v4", ""),
    OPENAI("OpenAI", "gpt-4o-mini", "https://api.openai.com/v1"),
    ANTHROPIC("Anthropic Claude", "claude-3-5-sonnet-20241022", "https://api.anthropic.com/v1"),
    GEMINI("Google Gemini", "gemini-2.0-flash", "https://generativelanguage.googleapis.com/v1beta"),
    OLLAMA("Ollama (Local LLM)", "llama3.2", "http://10.0.2.2:11434/v1")
}

@Serializable
enum class ThemeMode(val displayName: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

@Serializable
enum class VideoProviderMode(val displayName: String) {
    FREE_CINEMATIC_FRAMES("Free Realistic Reel"),
    HF_SPACE_GRADIO("HuggingFace Space"),
    LOCAL_VIDEO_API("Local ComfyUI/MP4")
}

@Serializable
data class AppSettings(
    val controllerMode: ControllerMode = ControllerMode.SIMULATED,
    val controllerBaseUrl: String = "http://192.168.1.50:3480",
    val controllerToken: String = "",
    val aiProvider: AiProvider = AiProvider.OFFLINE_LOCAL,
    val aiBaseUrl: String = "",
    val aiModel: String = AiProvider.OFFLINE_LOCAL.defaultModel,
    val aiApiKey: String = "",
    val voiceLanguageTag: String = "ta-IN",
    val strictTamilReplies: Boolean = true,
    val ttsEnabled: Boolean = true,
    val ttsPitch: Float = 0.88f,
    val ttsRate: Float = 1.02f,
    val autoListenLoop: Boolean = true,
    val ownerVoiceOnly: Boolean = true,
    val voiceMatchThreshold: Float = 0.84f,
    val hapticsEnabled: Boolean = true,
    val chimesEnabled: Boolean = true,
    val videoProviderMode: VideoProviderMode = VideoProviderMode.FREE_CINEMATIC_FRAMES,
    val videoEndpoint: String = "",
    val videoToken: String = "",
    val confirmSensitiveActions: Boolean = false,
    val securityPin: String = "1234",
    val securityArmed: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK
)

@Serializable
data class VeraSnapshot(
    val devices: List<SmartDevice>,
    val scenes: List<AutomationScene>,
    val events: List<ActivityEvent>,
    val energySeries: List<EnergyPoint>,
    val reviews: List<CustomerReview>,
    val inquiries: List<CustomerInquiry>,
    val posts: List<CampaignPost>,
    val profile: BusinessProfile,
    val insights: List<BusinessInsight>,
    val messages: List<ChatMessage>,
    val settings: AppSettings
)
