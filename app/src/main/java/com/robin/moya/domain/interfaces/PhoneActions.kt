package com.robin.moya.domain.interfaces

import com.robin.moya.domain.models.ProposedAction

data class ActionResult(val ok: Boolean, val message: String)

/** Executes one already-validated, allow-listed action. Never sends messages. */
interface PhoneActions {
    fun run(action: ProposedAction): ActionResult
}

object NoPhoneActions : PhoneActions {
    override fun run(action: ProposedAction) = ActionResult(false, "এই action এখানে চালানো যায় না।")
}
