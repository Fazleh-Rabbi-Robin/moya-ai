package com.robin.moya.domain.models

enum class Sender { User, Assistant }

data class ChatMessage(val sender: Sender, val text: String)
