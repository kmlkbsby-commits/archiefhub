package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.util.AppStrings
import com.example.util.LocationPermissionState
import com.example.util.LocationRegionHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationPermissionActionCard(
    languageCode: String,
    hasPreviouslyRequested: Boolean,
    isDetecting: Boolean,
    onMarkPermissionRequested: () -> Unit,
    onDetectRegion: () -> Unit,
    onSettingsLaunchFailed: () -> Unit,
    modifier: Modifier = Modifier,
    testStateOverride: LocationPermissionState? = null,
    onRequestPermissionOverride: (() -> Unit)? = null,
    onOpenAppSettingsOverride: (() -> Unit)? = null,
    onOpenDeviceLocationSettingsOverride: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = AppStrings.get(languageCode)

    var evaluatedState by remember(hasPreviouslyRequested) {
        mutableStateOf(LocationRegionHelper.evaluateLocationState(context, hasPreviouslyRequested))
    }

    DisposableEffect(lifecycleOwner, hasPreviouslyRequested) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                evaluatedState = LocationRegionHelper.evaluateLocationState(context, hasPreviouslyRequested)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMarkPermissionRequested()
        val updatedState = LocationRegionHelper.evaluateLocationState(
            context = context,
            wasPreviouslyRequested = true
        )
        evaluatedState = updatedState
        if (granted && updatedState == LocationPermissionState.GRANTED) {
            onDetectRegion()
        }
    }

    val effectiveState = testStateOverride ?: evaluatedState
    val isWarningState = effectiveState == LocationPermissionState.DENIED_CAN_RETRY ||
        effectiveState == LocationPermissionState.DENIED_PERMANENTLY ||
        effectiveState == LocationPermissionState.SERVICES_DISABLED

    val containerColor = if (isWarningState) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    }
    val contentColor = if (isWarningState) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("location_permission_action_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isWarningState) Icons.Default.LocationOff else Icons.Default.MyLocation,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (effectiveState) {
                        LocationPermissionState.DENIED_CAN_RETRY,
                        LocationPermissionState.DENIED_PERMANENTLY -> strings.locationPermissionDeniedTitle
                        LocationPermissionState.SERVICES_DISABLED -> strings.locationServicesOffTitle
                        LocationPermissionState.NOT_REQUESTED,
                        LocationPermissionState.GRANTED -> strings.locationDetectTitle
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = contentColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when (effectiveState) {
                    LocationPermissionState.DENIED_CAN_RETRY -> strings.locationPermissionDeniedBody
                    LocationPermissionState.DENIED_PERMANENTLY -> strings.locationPermissionPermanentBody
                    LocationPermissionState.SERVICES_DISABLED -> strings.locationServicesOffBody
                    LocationPermissionState.NOT_REQUESTED,
                    LocationPermissionState.GRANTED -> strings.locationDetectSubtitle
                },
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.92f)
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (effectiveState) {
                    LocationPermissionState.NOT_REQUESTED -> {
                        Button(
                            onClick = {
                                if (onRequestPermissionOverride != null) {
                                    onRequestPermissionOverride()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            enabled = !isDetecting,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_detect_region_location")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.detectRegionBtn)
                        }
                    }

                    LocationPermissionState.GRANTED -> {
                        Button(
                            onClick = onDetectRegion,
                            enabled = !isDetecting,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_detect_region_location")
                        ) {
                            if (isDetecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.detectingLocationLabel)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.detectRegionBtn)
                            }
                        }
                    }

                    LocationPermissionState.DENIED_CAN_RETRY -> {
                        Button(
                            onClick = {
                                if (onRequestPermissionOverride != null) {
                                    onRequestPermissionOverride()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_request_location_permission")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.allowLocationPermissionBtn)
                        }

                        OutlinedButton(
                            onClick = {
                                if (onOpenAppSettingsOverride != null) {
                                    onOpenAppSettingsOverride()
                                } else if (!LocationRegionHelper.openAppLocationSettings(context)) {
                                    onSettingsLaunchFailed()
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_open_location_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openAppSettingsBtn, color = contentColor)
                        }
                    }

                    LocationPermissionState.DENIED_PERMANENTLY -> {
                        Button(
                            onClick = {
                                if (onOpenAppSettingsOverride != null) {
                                    onOpenAppSettingsOverride()
                                } else if (!LocationRegionHelper.openAppLocationSettings(context)) {
                                    onSettingsLaunchFailed()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_open_location_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openAppSettingsBtn)
                        }

                        TextButton(
                            onClick = {
                                evaluatedState = LocationRegionHelper.evaluateLocationState(
                                    context = context,
                                    wasPreviouslyRequested = hasPreviouslyRequested
                                )
                                if (evaluatedState == LocationPermissionState.GRANTED) {
                                    onDetectRegion()
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_recheck_location_permission")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.recheckPermissionBtn, color = contentColor)
                        }
                    }

                    LocationPermissionState.SERVICES_DISABLED -> {
                        Button(
                            onClick = {
                                if (onOpenDeviceLocationSettingsOverride != null) {
                                    onOpenDeviceLocationSettingsOverride()
                                } else if (!LocationRegionHelper.openDeviceLocationSettings(context)) {
                                    onSettingsLaunchFailed()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_open_device_location_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openLocationSettingsBtn)
                        }

                        TextButton(
                            onClick = {
                                evaluatedState = LocationRegionHelper.evaluateLocationState(
                                    context = context,
                                    wasPreviouslyRequested = hasPreviouslyRequested
                                )
                                if (evaluatedState == LocationPermissionState.GRANTED) {
                                    onDetectRegion()
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_recheck_location_permission")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.recheckPermissionBtn, color = contentColor)
                        }
                    }
                }
            }
        }
    }
}
