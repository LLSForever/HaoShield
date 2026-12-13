package com.haoshield.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haoshield.domain.reader.ReaderChapter
import com.haoshield.domain.reader.ReaderEdition
import com.haoshield.domain.reader.ReaderSection
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

/**
 * The book's contents: every chapter, and under the open one its sections, with the section
 * you're in marked in seal red.
 */
@Composable
fun ReaderContents(
    edition: ReaderEdition,
    currentChapterId: String?,
    currentSections: List<ReaderSection>,
    currentSection: String?,
    onClose: () -> Unit,
    onOpenChapter: (ReaderChapter) -> Unit,
    onOpenSection: (ReaderSection) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HaoTheme.colors.paper)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onClose, label = "Back to the page")
        Text(
            text = edition.bookTitle,
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
        )
        Text(
            text = edition.editionLabel,
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
        )
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            edition.chapters.forEach { chapter ->
                val isCurrent = chapter.id == currentChapterId
                item(key = chapter.id) {
                    Text(
                        text = chapter.title,
                        style = HaoTheme.type.heading,
                        color = HaoTheme.colors.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = HaoTheme.spacing.xl + HaoTheme.spacing.sm)
                            .clickable { onOpenChapter(chapter) }
                            .padding(vertical = HaoTheme.spacing.sm),
                    )
                }
                if (isCurrent) {
                    items(currentSections, key = { "${chapter.id}#${it.anchor}" }) { section ->
                        val here = section.anchor == currentSection
                        Text(
                            text = section.title,
                            style = HaoTheme.type.body,
                            color = if (here) HaoTheme.colors.seal else HaoTheme.colors.inkSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = HaoTheme.spacing.xl)
                                .clickable { onOpenSection(section) }
                                .padding(start = HaoTheme.spacing.md, top = HaoTheme.spacing.xs, bottom = HaoTheme.spacing.xs),
                        )
                    }
                }
            }
        }
    }
}
