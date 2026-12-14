#pragma once
#include <QWidget>
#include <QVariantMap>

class QLabel;
class PreviewWidget;

class EditorScreen : public QWidget {
    Q_OBJECT
public:
    explicit EditorScreen(QWidget *parent = nullptr);
    void openProject(const QVariantMap &project);

signals:
    void backRequested();

private:
    QLabel *m_title;
    PreviewWidget *m_preview;
};
