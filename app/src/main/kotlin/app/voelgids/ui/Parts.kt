package app.voelgids.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Bird
import app.voelgids.core.BirdBook
import app.voelgids.core.matches
import coil3.compose.AsyncImage

/** A picture's address: a file that ships with the app, or a page on the web. */
fun picture(name: String) = if (name.startsWith("http")) name else "file:///android_asset/pictures/$name"

@Composable
fun Picture(name: String?, modifier: Modifier = Modifier, description: String? = null, faded: Boolean = false) {
    if (name == null) return
    AsyncImage(
        model = picture(name),
        contentDescription = description,
        contentScale = ContentScale.Fit,
        colorFilter = if (faded) remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) } else null,
        // outlines stand in for birds that have no picture yet
        modifier = modifier.alpha(if (name.startsWith("outline_")) 0.5f else if (faded) 0.6f else 1f),
    )
}

@Composable
fun Drawing(file: String, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Fit) =
    AsyncImage("file:///android_asset/ui/$file", null, modifier, contentScale = scale)

/** A bird on its group's colour. A bird we have no page for gets a plain outline. */
@Composable
fun BirdTile(book: BirdBook, bird: Bird?, modifier: Modifier = Modifier, faded: Boolean = false, width: Dp = 92.dp, height: Dp = 72.dp) {
    val ground = if (bird == null || faded) Ink.control else colour(book.groupOf(bird).colour)
    Box(modifier.size(width, height).clip(RoundedCornerShape(14.dp)).background(ground), contentAlignment = Alignment.Center) {
        Picture(bird?.media?.picture ?: "outline_sang.svg", Modifier.size(width * 0.87f, height * 0.86f), faded = faded)
    }
}

/** A name with the searched part in amber. */
fun marked(name: String, words: List<String>): AnnotatedString = buildAnnotatedString {
    append(name)
    for (r in matches(name, words)) addStyle(SpanStyle(color = Ink.amber), r.first, r.last + 1)
}

@Composable
fun BirdNames(name: String, english: String?, modifier: Modifier = Modifier, words: List<String> = emptyList(), below: (@Composable () -> Unit)? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(marked(name, words), style = Type.strong)
        if (english != null) Text(marked(english, words), style = Type.small, color = Ink.muted)
        below?.invoke()
    }
}

@Composable
fun BirdRow(
    book: BirdBook, bird: Bird?, name: String, english: String?, modifier: Modifier = Modifier, words: List<String> = emptyList(),
    faded: Boolean = false, onClick: (() -> Unit)?, below: (@Composable () -> Unit)? = null, end: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .heightIn(min = 88.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        BirdTile(book, bird, faded = faded)
        BirdNames(name, english, Modifier.weight(1f), words, below)
        end()
    }
}

@Composable
fun SeenMark() = Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.check, null, Modifier.size(18.dp), tint = Ink.green)
    Text(stringResource(R.string.seen), style = Type.tiny, fontWeight = FontWeight.SemiBold, color = Ink.green)
}

@Composable
fun IconButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, tint: Color = Ink.text, size: Dp = 24.dp, onClick: () -> Unit) {
    Box(modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(size), tint = tint)
    }
}

/** Every page: dark ground behind the status bar, a heading, then the content. */
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(Ink.ground).statusBarsPadding(), content = content)

@Composable
fun TopBar(title: String, sub: String? = null, onBack: (() -> Unit)? = null, titleSize: Int = 26, subColour: Color = Ink.muted, italic: Boolean = false, end: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = if (onBack == null) 20.dp else 6.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(Icons.back, stringResource(R.string.back), size = 26.dp, onClick = onBack)
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = Type.title.copy(fontSize = titleSize.sp))
            if (sub != null) Text(sub, style = Type.small, color = subColour, fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null)
        }
        end()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, colour: Color? = null) {
    Row(
        modifier.fillMaxWidth().background(Ink.ground).heightIn(min = 42.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (colour != null) Spacer(Modifier.size(14.dp).background(colour, RoundedCornerShape(4.dp)))
        Text(text, Modifier.semantics { heading() }, style = Type.section)
    }
}

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, ground: Color = Ink.amber, ink: Color = Ink.onAmber, enabled: Boolean = true, height: Dp = 54.dp, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = height).clip(RoundedCornerShape(height / 2)).background(if (enabled) ground else Ink.control)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = ink)
        Text(text, style = Type.button, color = if (enabled) ink else Ink.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun OutlineButton(text: String, modifier: Modifier = Modifier, colour: Color = Ink.amber, border: Color = colour, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(27.dp)).border(2.dp, border, RoundedCornerShape(27.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.button, color = colour) }
}

@Composable
fun TextLink(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = Ink.amber)
        Text(text, style = Type.small, fontWeight = FontWeight.SemiBold, color = Ink.amber)
    }
}

/** Two choices side by side, one of them on. */
@Composable
fun Switch(options: List<String>, selected: Int, modifier: Modifier = Modifier, fill: Boolean = false, onSelect: (Int) -> Unit) {
    Row(modifier.clip(RoundedCornerShape(27.dp)).background(Ink.control).padding(3.dp).height(IntrinsicSize.Min)) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            Box(
                (if (fill) Modifier.weight(1f) else Modifier).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(if (on) Ink.text else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }.semantics { this.selected = on }.padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text, style = Type.button, color = if (on) Ink.ground else Ink.text, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun SearchField(state: TextFieldState, hint: String, modifier: Modifier = Modifier, focus: Boolean = true) {
    val here = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (focus) LaunchedEffect(Unit) { here.requestFocus() }
    Row(modifier.height(54.dp).clip(RoundedCornerShape(27.dp)).background(Ink.text).padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            state, Modifier.weight(1f).focusRequester(here).semantics { contentDescription = hint }, lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = Type.body.copy(color = Color(0xFF1A2530)), cursorBrush = SolidColor(Color(0xFF1A2530)),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search), onKeyboardAction = { keyboard?.hide() },
            decorator = { field -> Box { if (state.text.isEmpty()) Text(hint, color = Color(0xFF55626C), maxLines = 1, overflow = TextOverflow.Ellipsis); field() } },
        )
        if (state.text.isNotEmpty()) IconButton(Icons.close, stringResource(R.string.clear), tint = Color(0xFF1A2530), size = 22.dp) { state.clearText() }
    }
}

/** The dots under book pages. */
@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().height(28.dp), Arrangement.Center, Alignment.CenterVertically) {
        repeat(count) { i ->
            val label = stringResource(R.string.page_number, i + 1)
            Box(Modifier.height(28.dp).clickable(role = Role.Tab, onClickLabel = label) { onSelect(i) }.semantics { contentDescription = label; selected = i == current }.padding(horizontal = 4.dp), Alignment.Center) {
                Spacer(Modifier.size(if (i == current) 22.dp else 8.dp, 8.dp).background(if (i == current) Ink.amber else Ink.outline, RoundedCornerShape(4.dp)))
            }
        }
    }
}

@Composable
fun Gap(width: Dp = 0.dp, height: Dp = 0.dp) = Spacer(Modifier.width(width).height(height))

/** A round button without its own looks. */
fun Modifier.pressable(onClick: () -> Unit) = clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClick)
