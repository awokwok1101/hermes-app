package com.m57.hermescontrol.ui.chat.components.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Lucide-style 24x24 stroke icons (https://lucide.dev/icons/)
 * compiled directly as Compose [ImageVector]s so Timeline Summary and tool
 * details stay crisp without adding an extra external icon dependency.
 */
internal object LucideIcons {
    private const val STROKE = 1.85f
    private val STROKE_BRUSH = SolidColor(Color.Black)

    private fun lucide(
        name: String,
        strokeWidth: Float = STROKE,
        block: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector
            .Builder(
                name = "lucide_$name",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(
                fill = null,
                stroke = STROKE_BRUSH,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            ).build()

    /** Matches the dimmed dotted-clock indicator from the summary bar reference. */
    val ClockDotted: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "lucide_clock_dotted",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).path(
                fill = null,
                stroke = STROKE_BRUSH,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Solid arc from 12 o'clock clockwise to ~9 o'clock
                moveTo(12f, 2f)
                arcToRelative(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, -9.8f, 8f)
                // Clock hands
                moveTo(12f, 7f)
                lineTo(12f, 12f)
                lineTo(15.5f, 14f)
            }.path(
                fill = STROKE_BRUSH,
                stroke = null,
            ) {
                // Dotted segment along the top-left arc
                moveTo(4.1f, 6.2f)
                arcToRelative(1.05f, 1.05f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(6.3f, 3.8f)
                arcToRelative(1.05f, 1.05f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(9.0f, 2.4f)
                arcToRelative(1.05f, 1.05f, 0f, true, true, 0.01f, 0f)
                close()
            }.build()
    }

    val Clock: ImageVector by lazy {
        lucide("clock") {
            moveTo(22f, 12f)
            arcToRelative(10f, 10f, 0f, true, true, -20f, 0f)
            arcToRelative(10f, 10f, 0f, true, true, 20f, 0f)
            moveTo(12f, 6f)
            lineTo(12f, 12f)
            lineTo(16f, 14f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucide("chevron_right", strokeWidth = 2f) {
            moveTo(9f, 18f)
            lineTo(15f, 12f)
            lineTo(9f, 6f)
        }
    }

    val ArrowLeft: ImageVector by lazy {
        lucide("arrow_left") {
            moveTo(12f, 19f)
            lineTo(5f, 12f)
            lineTo(12f, 5f)
            moveTo(19f, 12f)
            lineTo(5f, 12f)
        }
    }

    val Close: ImageVector by lazy {
        lucide("x") {
            moveTo(18f, 6f)
            lineTo(6f, 18f)
            moveTo(6f, 6f)
            lineTo(18f, 18f)
        }
    }

    val Terminal: ImageVector by lazy {
        lucide("terminal") {
            moveTo(4f, 17f)
            lineTo(10f, 11f)
            lineTo(4f, 5f)
            moveTo(12f, 19f)
            lineTo(20f, 19f)
        }
    }

    val FileText: ImageVector by lazy {
        lucide("file_text") {
            moveTo(15f, 2f)
            lineTo(6f, 2f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            lineTo(4f, 20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            lineTo(18f, 22f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            lineTo(20f, 7f)
            close()
            moveTo(14f, 2f)
            lineTo(14f, 8f)
            lineTo(20f, 8f)
            moveTo(16f, 13f)
            lineTo(8f, 13f)
            moveTo(16f, 17f)
            lineTo(8f, 17f)
            moveTo(10f, 9f)
            lineTo(8f, 9f)
        }
    }

    val FilePen: ImageVector by lazy {
        lucide("file_pen") {
            moveTo(12.5f, 22f)
            lineTo(18f, 22f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            lineTo(20f, 7f)
            lineTo(15f, 2f)
            lineTo(6f, 2f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            lineTo(4f, 13.5f)
            moveTo(14f, 2f)
            lineTo(14f, 8f)
            lineTo(20f, 8f)
            moveTo(3f, 21f)
            lineTo(3.5f, 18.5f)
            lineTo(9.5f, 12.5f)
            lineTo(11.5f, 14.5f)
            lineTo(5.5f, 20.5f)
            close()
        }
    }

    val Search: ImageVector by lazy {
        lucide("search") {
            moveTo(19f, 11f)
            arcToRelative(8f, 8f, 0f, true, true, -16f, 0f)
            arcToRelative(8f, 8f, 0f, true, true, 16f, 0f)
            moveTo(21f, 21f)
            lineTo(16.65f, 16.65f)
        }
    }

    val Globe: ImageVector by lazy {
        lucide("globe") {
            moveTo(22f, 12f)
            arcToRelative(10f, 10f, 0f, true, true, -20f, 0f)
            arcToRelative(10f, 10f, 0f, true, true, 20f, 0f)
            moveTo(2f, 12f)
            lineTo(22f, 12f)
            moveTo(12f, 2f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, 4f, 10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, -4f, 10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, -4f, -10f)
            arcToRelative(15.3f, 15.3f, 0f, false, true, 4f, -10f)
        }
    }

    val MousePointerClick: ImageVector by lazy {
        lucide("mouse_pointer_click") {
            moveTo(9f, 9f)
            lineTo(14f, 21f)
            lineTo(15.8f, 15.8f)
            lineTo(21f, 14f)
            close()
            moveTo(14f, 4.1f)
            lineTo(12f, 6f)
            moveTo(5.1f, 8f)
            lineTo(2.9f, 8.6f)
            moveTo(6f, 12f)
            lineTo(4.1f, 14f)
            moveTo(7.2f, 2.2f)
            lineTo(8f, 5.1f)
        }
    }

    val Sparkles: ImageVector by lazy {
        lucide("sparkles") {
            moveTo(12f, 3f)
            lineTo(14.1f, 8.9f)
            lineTo(20f, 11f)
            lineTo(14.1f, 13.1f)
            lineTo(12f, 19f)
            lineTo(9.9f, 13.1f)
            lineTo(4f, 11f)
            lineTo(9.9f, 8.9f)
            close()
        }
    }

    val Database: ImageVector by lazy {
        lucide("database") {
            moveTo(21f, 5f)
            arcToRelative(9f, 3f, 0f, true, true, -18f, 0f)
            arcToRelative(9f, 3f, 0f, true, true, 18f, 0f)
            moveTo(3f, 5f)
            lineTo(3f, 19f)
            arcToRelative(9f, 3f, 0f, false, false, 18f, 0f)
            lineTo(21f, 5f)
            moveTo(3f, 12f)
            arcToRelative(9f, 3f, 0f, false, false, 18f, 0f)
        }
    }

    val GitBranch: ImageVector by lazy {
        lucide("git_branch") {
            moveTo(6f, 3f)
            lineTo(6f, 15f)
            moveTo(21f, 6f)
            arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
            arcToRelative(3f, 3f, 0f, true, true, 6f, 0f)
            moveTo(9f, 18f)
            arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
            arcToRelative(3f, 3f, 0f, true, true, 6f, 0f)
            moveTo(18f, 9f)
            arcToRelative(9f, 9f, 0f, false, true, -9f, 9f)
        }
    }

    val Image: ImageVector by lazy {
        lucide("image") {
            moveTo(5f, 3f)
            lineTo(19f, 3f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(21f, 19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(5f, 21f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(3f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            moveTo(11f, 9f)
            arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
            arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
            moveTo(21f, 15f)
            lineTo(17.9f, 11.9f)
            arcToRelative(2f, 2f, 0f, false, false, -2.8f, 0f)
            lineTo(6f, 21f)
        }
    }

    val Video: ImageVector by lazy {
        lucide("video") {
            moveTo(22f, 8f)
            lineTo(16f, 12f)
            lineTo(22f, 16f)
            close()
            moveTo(4f, 6f)
            lineTo(14f, 6f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(16f, 16f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(4f, 18f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(2f, 8f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
        }
    }

    val Volume2: ImageVector by lazy {
        lucide("volume_2") {
            moveTo(11f, 5f)
            lineTo(6f, 9f)
            lineTo(2f, 9f)
            lineTo(2f, 15f)
            lineTo(6f, 15f)
            lineTo(11f, 19f)
            close()
            moveTo(15.54f, 8.46f)
            arcToRelative(5f, 5f, 0f, false, true, 0f, 7.07f)
            moveTo(19.07f, 4.93f)
            arcToRelative(10f, 10f, 0f, false, true, 0f, 14.14f)
        }
    }

    val ListTodo: ImageVector by lazy {
        lucide("list_todo") {
            moveTo(3f, 5f)
            lineTo(9f, 5f)
            lineTo(9f, 11f)
            lineTo(3f, 11f)
            close()
            moveTo(3f, 17f)
            lineTo(5f, 19f)
            lineTo(9f, 15f)
            moveTo(13f, 6f)
            lineTo(21f, 6f)
            moveTo(13f, 12f)
            lineTo(21f, 12f)
            moveTo(13f, 18f)
            lineTo(21f, 18f)
        }
    }

    val Monitor: ImageVector by lazy {
        lucide("monitor") {
            moveTo(4f, 3f)
            lineTo(20f, 3f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(22f, 15f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(4f, 17f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(2f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            moveTo(8f, 21f)
            lineTo(16f, 21f)
            moveTo(12f, 17f)
            lineTo(12f, 21f)
        }
    }

    val SlidersHorizontal: ImageVector by lazy {
        lucide("sliders_horizontal") {
            moveTo(21f, 4f)
            lineTo(14f, 4f)
            moveTo(10f, 4f)
            lineTo(3f, 4f)
            moveTo(21f, 12f)
            lineTo(12f, 12f)
            moveTo(8f, 12f)
            lineTo(3f, 12f)
            moveTo(21f, 20f)
            lineTo(16f, 20f)
            moveTo(12f, 20f)
            lineTo(3f, 20f)
            moveTo(14f, 2f)
            lineTo(14f, 6f)
            moveTo(8f, 10f)
            lineTo(8f, 14f)
            moveTo(16f, 18f)
            lineTo(16f, 22f)
        }
    }

    val MessageSquare: ImageVector by lazy {
        lucide("message_square") {
            moveTo(21f, 15f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(7f, 17f)
            lineTo(3f, 21f)
            lineTo(3f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            lineTo(19f, 3f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            close()
        }
    }

    val BookOpen: ImageVector by lazy {
        lucide("book_open") {
            moveTo(2f, 3f)
            lineTo(8f, 3f)
            arcToRelative(4f, 4f, 0f, false, true, 4f, 4f)
            lineTo(12f, 21f)
            arcToRelative(3f, 3f, 0f, false, false, -3f, -3f)
            lineTo(2f, 18f)
            close()
            moveTo(22f, 3f)
            lineTo(16f, 3f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, 4f)
            lineTo(12f, 21f)
            arcToRelative(3f, 3f, 0f, false, true, 3f, -3f)
            lineTo(22f, 18f)
            close()
        }
    }

    val Code2: ImageVector by lazy {
        lucide("code_2") {
            moveTo(18f, 16f)
            lineTo(22f, 12f)
            lineTo(18f, 8f)
            moveTo(6f, 8f)
            lineTo(2f, 12f)
            lineTo(6f, 16f)
            moveTo(14.5f, 4f)
            lineTo(9.5f, 20f)
        }
    }

    val TriangleAlert: ImageVector by lazy {
        lucide("triangle_alert") {
            moveTo(21.73f, 18f)
            lineTo(13.73f, 4f)
            arcToRelative(2f, 2f, 0f, false, false, -3.48f, 0f)
            lineTo(2.27f, 18f)
            arcToRelative(2f, 2f, 0f, false, false, 1.71f, 3f)
            lineTo(20.02f, 21f)
            arcToRelative(2f, 2f, 0f, false, false, 1.71f, -3f)
            moveTo(12f, 9f)
            lineTo(12f, 13f)
            moveTo(12f, 17f)
            lineTo(12.01f, 17f)
        }
    }

    val CircleAlert: ImageVector by lazy {
        lucide("circle_alert") {
            moveTo(22f, 12f)
            arcToRelative(10f, 10f, 0f, true, true, -20f, 0f)
            arcToRelative(10f, 10f, 0f, true, true, 20f, 0f)
            moveTo(12f, 8f)
            lineTo(12f, 12f)
            moveTo(12f, 16f)
            lineTo(12.01f, 16f)
        }
    }

    val Wrench: ImageVector by lazy {
        lucide("wrench") {
            moveTo(14.7f, 6.3f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 1.4f)
            lineTo(16.3f, 9.3f)
            arcToRelative(1f, 1f, 0f, false, false, 1.4f, 0f)
            lineTo(21.47f, 5.53f)
            arcToRelative(6f, 6f, 0f, false, true, -7.94f, 7.94f)
            lineTo(6.62f, 20.38f)
            arcToRelative(2.12f, 2.12f, 0f, true, true, -3f, -3f)
            lineTo(10.53f, 10.47f)
            arcToRelative(6f, 6f, 0f, false, true, 7.94f, -7.94f)
            close()
        }
    }

    /** Maps every canonical Hermes tool name to a distinct Lucide icon. */
    fun forTool(
        toolName: String?,
        isFailed: Boolean = false,
    ): ImageVector {
        if (isFailed) return TriangleAlert
        return when (toolName?.lowercase()?.trim()) {
            "terminal", "read_terminal", "browser_console", "bash", "shell" -> {
                Terminal
            }

            "execute_code" -> {
                Code2
            }

            "read_file" -> {
                FileText
            }

            "write_file", "edit_file", "patch" -> {
                FilePen
            }

            "web_search", "search_files", "session_search", "tool_search", "x_search", "grep" -> {
                Search
            }

            "web_extract",
            "browser_navigate",
            "browser_back",
            "browser_snapshot",
            "browser_get_images",
            "browser_cdp",
            -> {
                Globe
            }

            "browser_click", "browser_scroll", "browser_press", "browser_type", "browser_fill" -> {
                MousePointerClick
            }

            "memory" -> {
                Database
            }

            "fact_store", "fact_feedback" -> {
                Sparkles
            }

            "delegate_task", "project_create", "project_list", "project_switch" -> {
                GitBranch
            }

            "image_generate", "vision_analyze", "browser_vision" -> {
                Image
            }

            "video_generate" -> {
                Video
            }

            "text_to_speech" -> {
                Volume2
            }

            "todo", "todo_list" -> {
                ListTodo
            }

            "cronjob", "cronjob_manage" -> {
                Clock
            }

            "computer_use" -> {
                Monitor
            }

            "process", "process_manage", "skill_manage" -> {
                SlidersHorizontal
            }

            "skill_view", "skills_list", "tool_describe" -> {
                BookOpen
            }

            "clarify", "send_message", "browser_dialog" -> {
                MessageSquare
            }

            else -> {
                val lower = toolName?.lowercase().orEmpty()
                when {
                    "search" in lower || "find" in lower || "grep" in lower -> Search
                    "file" in lower || "read" in lower -> FileText
                    "edit" in lower || "write" in lower || "patch" in lower -> FilePen
                    "web" in lower || "url" in lower || "browse" in lower || "http" in lower -> Globe
                    "term" in lower || "shell" in lower || "exec" in lower || "cmd" in lower -> Terminal
                    "code" in lower -> Code2
                    "error" in lower || "fail" in lower -> CircleAlert
                    else -> Wrench
                }
            }
        }
    }
}
