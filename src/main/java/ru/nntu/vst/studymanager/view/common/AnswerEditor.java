package ru.nntu.vst.studymanager.view.common;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.textfield.TextArea;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorMode;
import io.jmix.flowui.kit.component.codeeditor.JmixCodeEditor;
import ru.nntu.vst.studymanager.entity.AnswerType;
import ru.nntu.vst.studymanager.entity.ProgrammingLanguage;

/** Shared server-side field factory. Code is displayed and stored as text, never executed. */
public final class AnswerEditor {
    private AnswerEditor() {}

    public static HasValue<?, String> create(String label, String id, String value,
                                             AnswerType type, ProgrammingLanguage language, boolean readOnly) {
        if (type == AnswerType.CODE) {
            JmixCodeEditor editor = new JmixCodeEditor();
            editor.setId(id);
            editor.setLabel(label);
            editor.setWidthFull();
            editor.setHeight("360px");
            editor.setMode(mode(language));
            editor.setShowLineNumbers(true);
            editor.setShowPrintMargin(false);
            editor.setDefaultSuggestionsEnabled(!readOnly);
            editor.setLiveSuggestionsEnabled(!readOnly);
            editor.setValue(value == null ? "" : value);
            editor.setReadOnly(readOnly);
            return editor;
        }
        TextArea editor = new TextArea(label);
        editor.setId(id);
        editor.setWidthFull();
        editor.setValue(value == null ? "" : value);
        editor.setReadOnly(readOnly);
        return editor;
    }

    public static Component component(HasValue<?, String> field) {
        return (Component) field;
    }

    private static CodeEditorMode mode(ProgrammingLanguage language) {
        if (language == null) return CodeEditorMode.PLAIN_TEXT;
        return switch (language) {
            case C, CPP -> CodeEditorMode.C_CPP;
            case JAVA -> CodeEditorMode.JAVA;
            case PYTHON -> CodeEditorMode.PYTHON;
            case CSHARP -> CodeEditorMode.CSHARP;
            case JAVASCRIPT -> CodeEditorMode.JAVASCRIPT;
            case TYPESCRIPT -> CodeEditorMode.TYPESCRIPT;
            case SQL -> CodeEditorMode.SQL;
            case HTML -> CodeEditorMode.HTML;
            case CSS -> CodeEditorMode.CSS;
        };
    }
}
