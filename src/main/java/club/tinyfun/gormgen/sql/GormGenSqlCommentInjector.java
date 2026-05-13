package club.tinyfun.gormgen.sql;

import com.intellij.lang.injection.MultiHostInjector;
import com.intellij.lang.injection.MultiHostRegistrar;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.sql.psi.SqlLanguage;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class GormGenSqlCommentInjector implements MultiHostInjector, DumbAware {
    private static final Pattern SQL_START = Pattern.compile(
            "^(select|insert\\b|update\\b|delete\\b|with\\b|replace\\b|create\\b|alter\\b|drop\\b|truncate\\b|merge\\b|explain\\b).*",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    @Override
    public void getLanguagesToInject(@NotNull MultiHostRegistrar registrar, @NotNull PsiElement context) {
        if (!(context instanceof PsiComment comment) || !(comment instanceof PsiLanguageInjectionHost)) {
            return;
        }
        if (!isGoFile(comment.getContainingFile()) || !isLineComment(comment)) {
            return;
        }
        if (!startsSql(comment) || hasSqlStartBefore(comment)) {
            return;
        }

        List<CommentPart> parts = collectSqlCommentBlock(comment);
        if (parts.isEmpty()) {
            return;
        }

        registrar.startInjecting(SqlLanguage.INSTANCE)
                .makeInspectionsLenient(true)
                .frankensteinInjection(true);

        for (CommentPart part : parts) {
            registrar.addPlace(null, "\n", part.host, part.range);
        }

        registrar.doneInjecting();
    }

    @Override
    public @NotNull List<? extends Class<? extends PsiElement>> elementsToInjectIn() {
        return Collections.singletonList(PsiComment.class);
    }

    private static boolean isGoFile(PsiFile file) {
        return file != null && "go".equalsIgnoreCase(file.getFileType().getName());
    }

    private static List<CommentPart> collectSqlCommentBlock(PsiComment firstComment) {
        List<CommentPart> parts = new ArrayList<>();
        PsiElement current = firstComment;

        while (current != null) {
            if (current instanceof PsiComment comment) {
                if (!isLineComment(comment)) {
                    break;
                }
                TextRange range = sqlTextRange(comment);
                if (!range.isEmpty()) {
                    parts.add(new CommentPart((PsiLanguageInjectionHost) comment, range));
                }
                current = current.getNextSibling();
                continue;
            }

            if (isWhitespace(current)) {
                if (containsBlankLine(current)) {
                    break;
                }
                current = current.getNextSibling();
                continue;
            }

            break;
        }

        return parts;
    }

    private static boolean hasSqlStartBefore(PsiComment comment) {
        PsiElement current = comment.getPrevSibling();

        while (current != null) {
            if (isWhitespace(current)) {
                if (containsBlankLine(current)) {
                    return false;
                }
                current = current.getPrevSibling();
                continue;
            }

            if (!(current instanceof PsiComment previousComment) || !isLineComment(previousComment)) {
                return false;
            }

            if (startsSql(previousComment)) {
                return true;
            }

            current = current.getPrevSibling();
        }

        return false;
    }

    private static boolean startsSql(PsiComment comment) {
        String text = commentBody(comment).trim().toLowerCase(Locale.ROOT);
        return SQL_START.matcher(text).matches();
    }

    private static boolean isLineComment(PsiComment comment) {
        return comment.getText().startsWith("//");
    }

    private static String commentBody(PsiComment comment) {
        String text = comment.getText();
        int start = contentStartOffset(text);
        return start >= text.length() ? "" : text.substring(start);
    }

    private static TextRange sqlTextRange(PsiComment comment) {
        String text = comment.getText();
        return TextRange.create(contentStartOffset(text), text.length());
    }

    private static int contentStartOffset(String text) {
        if (!text.startsWith("//")) {
            return 0;
        }

        int start = 2;
        if (start < text.length()) {
            char c = text.charAt(start);
            if (c == ' ' || c == '\t') {
                start++;
            }
        }

        return start;
    }

    private static boolean isWhitespace(PsiElement element) {
        String text = element.getText();
        return text == null || text.trim().isEmpty();
    }

    private static boolean containsBlankLine(PsiElement element) {
        String text = element.getText();
        if (text == null) {
            return false;
        }

        int newlineCount = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                newlineCount++;
                if (newlineCount > 1) {
                    return true;
                }
            }
        }
        return false;
    }

    private record CommentPart(PsiLanguageInjectionHost host, TextRange range) {
    }
}
