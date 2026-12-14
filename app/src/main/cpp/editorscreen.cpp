#include "editorscreen.h"
#include <QHBoxLayout>
#include <QLabel>
#include <QList>
#include <QPainter>
#include <QPushButton>
#include <QScrollArea>
#include <QToolButton>
#include <QVBoxLayout>

// ---------- Preview do vídeo ----------
class PreviewWidget : public QWidget {
public:
    explicit PreviewWidget(QWidget *parent = nullptr) : QWidget(parent) { setMinimumHeight(200); }
    void setProject(const QString &res, const QColor &bg) {
        const QStringList s = res.split('x');
        if (s.size() == 2 && s[1].toInt() > 0) m_aspect = s[0].toDouble() / s[1].toDouble();
        m_bg = bg;
        update();
    }
protected:
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.fillRect(rect(), QColor("#1a1a1a"));
        const double h = qMin(height() - 16.0, (width() - 16.0) / m_aspect);
        const double w = h * m_aspect;
        const QRectF r((width() - w) / 2, (height() - h) / 2, w, h);
        p.fillRect(r, m_bg);
        p.setPen(QColor("#666"));
        p.drawRect(r);
    }
private:
    double m_aspect = 9.0 / 16.0;
    QColor m_bg = Qt::black;
};

// ---------- Timeline ----------
class TimelineWidget : public QWidget {
public:
    explicit TimelineWidget(QWidget *parent = nullptr) : QWidget(parent) { setMinimumHeight(150); }
protected:
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.fillRect(rect(), QColor("#0b0d1a"));
        p.fillRect(0, 0, width(), 22, QColor("#0f1222"));
        p.setPen(Qt::white);
        p.drawText(QRect(0, 0, width(), 22), Qt::AlignCenter, "00:00:00");
        p.setPen(QPen(QColor("#ff3b30"), 2));
        p.drawLine(width() / 2, 22, width() / 2, height());
    }
};

// ---------- Tela do editor ----------
EditorScreen::EditorScreen(QWidget *parent) : QWidget(parent) {
    setAttribute(Qt::WA_StyledBackground, true);
    setStyleSheet(
        "EditorScreen{background:#0b0d1a;}"
        "QLabel{color:white;font-weight:bold;}"
        "QToolButton{color:#9aa3c0;border:0;font-size:20px;padding:8px;}"
        "QToolButton:disabled{color:#3a4060;}"
        "QPushButton{color:#9aa3c0;background:transparent;border:0;padding:12px 14px;}");

    auto *root = new QVBoxLayout(this);
    root->setContentsMargins(0, 0, 0, 0);
    root->setSpacing(0);

    // Barra superior
    auto *top = new QWidget;
    top->setStyleSheet("background:#121629;");
    auto *topLay = new QHBoxLayout(top);
    auto *back = new QToolButton;
    back->setText(QString::fromUtf8("←"));
    m_title = new QLabel("Novo projeto");
    topLay->addWidget(back);
    topLay->addWidget(m_title, 1);
    root->addWidget(top);
    connect(back, &QToolButton::clicked, this, &EditorScreen::backRequested);

    // Preview
    m_preview = new PreviewWidget;
    root->addWidget(m_preview, 5);

    // Controles
    auto *controls = new QWidget;
    controls->setStyleSheet("background:#0f1222;");
    auto *cl = new QHBoxLayout(controls);
    const QStringList icons = {"↶", "↷", "⏮", "▶", "⏭", "⊕", "⛶"};
    for (int i = 0; i < icons.size(); ++i) {
        auto *b = new QToolButton;
        b->setText(icons[i]);
        b->setEnabled(i > 1);   // desfazer/refazer desativados por enquanto
        cl->addWidget(b);
    }
    root->addWidget(controls);

    // Timeline
    root->addWidget(new TimelineWidget, 4);

    // Ferramentas (rolagem horizontal)
    auto *scroll = new QScrollArea;
    scroll->setFixedHeight(110);   // altura da barra (era 64) - mude aqui para ajustar
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setVerticalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    auto *tools = new QWidget;
    tools->setStyleSheet("background:#0f1222;");
    auto *tl = new QHBoxLayout(tools);

    // Para criar uma ferramenta nova, adicione uma linha aqui: {"ícone", "Nome"}
    const QList<QPair<QString, QString>> list = {
        {QString::fromUtf8("＋"), "Adicionar"},
        {QString::fromUtf8("🤖"), "IA"},
        {QString::fromUtf8("📁"), "Biblioteca"},
        {QString::fromUtf8("⬆"), "Upscale"},
        {QString::fromUtf8("💬"), "Legendas"},
        {QString::fromUtf8("🔗"), "Link"},
        {QString::fromUtf8("📜"), "Scripts do AE"},
        {QString::fromUtf8("🧹"), "Remover BG"},
        {QString::fromUtf8("✂"), "Separar partes"},
        {QString::fromUtf8("🎨"), "Colorizar"},
        {QString::fromUtf8("🌊"), "Profundidade"}};

    for (const auto &t : list) {
        auto *b = new QToolButton;
        b->setText(t.first + "\n" + t.second);
        b->setMinimumSize(92, 90);   // área de toque maior
        const QString cor = (t.second == "Adicionar") ? "#00e676" : "#9aa3c0";
        b->setStyleSheet(QString("QToolButton{font-size:14px;color:%1;padding:6px;}").arg(cor));
        tl->addWidget(b);
    }
    scroll->setWidget(tools);
    root->addWidget(scroll);
}

void EditorScreen::openProject(const QVariantMap &p) {
    m_title->setText(p.value("name").toString());
    m_preview->setProject(p.value("resolution", "1080x1920").toString(),
                          QColor(p.value("background", "#000000").toString()));
}
