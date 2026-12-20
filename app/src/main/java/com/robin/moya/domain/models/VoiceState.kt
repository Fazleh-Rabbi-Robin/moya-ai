package com.robin.moya.domain.models

/** Every state the assistant can be in. The UI renders one look per state. */
enum class VoiceState(val title: String, val hintBn: String) {
    Idle("Idle", "ট্যাপ করে কথা বলো"),
    Listening("Listening", "শুনছি…"),
    Processing("Processing", "বুঝছি…"),
    Speaking("Speaking", "বলছি…"),
    ActionPending("Action pending", "কাজটা করছি…"),
    ConfirmationRequired("Confirmation required", "পাঠানোর আগে নিশ্চিত করো"),
    Error("Error", "কিছু একটা ঠিকমতো হয়নি"),
}
