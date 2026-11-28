package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.model.PlayableTrack
import com.example.data.model.UserPlaylist

@Composable
fun PlaylistPickerDialog(
    track: PlayableTrack,
    cloudPlaylists: List<UserPlaylist>,
    offlinePlaylists: List<OfflinePlaylistEntity>,
    onAddToCloudPlaylist: (UserPlaylist) -> Unit,
    onAddToOfflinePlaylist: (OfflinePlaylistEntity) -> Unit,
    onCreateCloudPlaylist: (String, String) -> Unit,
    onCreateOfflinePlaylist: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var newTitle by remember { mutableStateOf("") }
    var createOffline by remember { mutableStateOf(track.isLocalDeviceFile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add \"${track.title}\" to Playlist",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text(if (createOffline) "New Offline Playlist" else "New Cloud Playlist") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newTitle.isNotBlank()) {
                                if (createOffline) onCreateOfflinePlaylist(newTitle, "")
                                else onCreateCloudPlaylist(newTitle, "")
                                newTitle = ""
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Create playlist")
                    }
                }
                if (!track.isLocalDeviceFile) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = { createOffline = false }) {
                            Text(
                                "Cloud",
                                color = if (!createOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { createOffline = true }) {
                            Text(
                                "Offline",
                                color = if (createOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    if (!track.isLocalDeviceFile) {
                        items(cloudPlaylists, key = { "cloud_${it.id}" }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        onAddToCloudPlaylist(pl)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(pl.title, style = MaterialTheme.typography.titleSmall)
                                        Text("${pl.songIds.size} songs • Cloud Synced", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    items(offlinePlaylists, key = { "offline_${it.id}" }) { pl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onAddToOfflinePlaylist(pl)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.OfflinePin, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Column {
                                    Text(pl.name, style = MaterialTheme.typography.titleSmall)
                                    Text("Offline Playlist", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
