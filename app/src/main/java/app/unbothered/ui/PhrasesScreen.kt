package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhrasesScreen(
    custom: Set<String>,
    builtIn: List<String>,
    disabled: Set<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onToggle: (String) -> Unit,
    onBack: () -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    fun submit() {
        if (draft.isNotBlank()) onAdd(draft)
        draft = ""
    }

    Column(
        Modifier.fillMaxSize().background(C.Surface).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Row(Modifier.padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(C.Card).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Ic.Back, contentDescription = "Back", tint = C.Ink, modifier = Modifier.size(20.dp))
            }
        }
        Text("Filter phrases", style = T.display)
        Text(
            "A voicemail is hidden when its transcript matches enough of these. Any one of your own phrases is enough on its own.",
            style = T.body, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )

        GroupLabel("Your phrases")
        CardBox {
            Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.Surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (draft.isEmpty()) Text("e.g. extended warranty", style = T.body.copy(color = C.Faint))
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = T.body.copy(color = C.Ink),
                        cursorBrush = SolidColor(C.SkyDeep),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.Sky).clickable { submit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Ic.Plus, contentDescription = "Add phrase", tint = C.Ink, modifier = Modifier.size(20.dp))
                }
            }
            if (custom.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    custom.forEach { p -> Chip(p, onClick = { onRemove(p) }, trailing = Ic.Close) }
                }
            }
        }

        GroupLabel("Built in")
        CardBox {
            Text(
                "Tap a phrase to switch it off. Tap again to bring it back.",
                style = T.small, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
            )
            FlowRow(
                Modifier.padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                builtIn.forEach { p -> Chip(p, onClick = { onToggle(p) }, struck = p in disabled) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
