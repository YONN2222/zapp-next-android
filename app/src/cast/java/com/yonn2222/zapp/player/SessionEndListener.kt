package com.yonn2222.zapp.player

import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener

/** Tells when casting is really over, not only interrupted because the Wi-Fi was gone for a moment. */
class SessionEndListener(private val onEnded: () -> Unit) : SessionManagerListener<CastSession> {

	override fun onSessionEnded(session: CastSession, error: Int) = onEnded()
	override fun onSessionStartFailed(session: CastSession, error: Int) = onEnded()
	override fun onSessionResumeFailed(session: CastSession, error: Int) = onEnded()

	override fun onSessionStarting(session: CastSession) = Unit
	override fun onSessionStarted(session: CastSession, sessionId: String) = Unit
	override fun onSessionEnding(session: CastSession) = Unit
	override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
	override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = Unit
	override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
}
