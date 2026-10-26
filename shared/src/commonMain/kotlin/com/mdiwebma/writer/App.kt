package com.mdiwebma.writer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.request.crossfade
import com.denser.hyphen.state.rememberHyphenTextState
import com.mdiwebma.writer.editor.BookLineMarkdownEditor

private const val INITIAL_MARKDOWN = """# Hyphen Markdown Editor

Compose Multiplatform으로 마이그레이션된 **마크다운 에디터**입니다.

### 지원 스타일
- **Bold**, *Italic*, __Underline__, ~~Strikethrough~~
- ==Highlight== 및 `Inline Code`
- 체크리스트:
  - [x] hyphen 모듈 commonMain 복사
  - [x] BookLineMarkdownEditor & HyphenToolbar 연동
  - [ ] 추가 기능 고도화

```kotlin
fun main() {
    println("Hello, Writer with Hyphen!")
}
```

> 여기에 인용구를 작성할 수 있습니다.

### 이미지 로드 테스트
![Compose Logo](https://raw.githubusercontent.com/JetBrains/compose-multiplatform/master/artwork/compose-logo.png)

스크롤바 테스트를 위해 긴 텍스트를 포함합니다:
- 줄 1: 에디터 오른쪽에 수직 스크롤바가 표시됩니다.
- 줄 2: 창 크기를 줄여도 부드럽게 스크롤할 수 있습니다.
- 줄 3: 상단 서식 툴바는 마우스 휠, 좌우 드래그, 하단 수평 스크롤바로 스크롤할 수 있습니다.
- 줄 4: 서식 툴바의 다양한 기능들을 자유롭게 사용해보세요.
- 줄 5: 표(Table), 수평선(HR), 취소선, 글자 색상 스타일 등을 지원합니다.
"""

@Composable
@Preview
fun App() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .crossfade(true)
            .build()
    }

    MaterialTheme {
        val editorState = remember {
            com.denser.hyphen.state.HyphenTextState().apply {
                setMarkdown(INITIAL_MARKDOWN)
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeContentPadding()
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                BookLineMarkdownEditor(
                    state = editorState,
                    showToolbar = true,
                    showBorder = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
            }
        }
    }
}
