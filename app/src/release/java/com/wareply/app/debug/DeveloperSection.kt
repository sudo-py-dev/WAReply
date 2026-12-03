// Release builds have no developer section; Settings never calls this because FAKE_CHAT is false.
package com.wareply.app.debug

import androidx.compose.runtime.Composable

@Composable
fun DeveloperSection() = Unit
