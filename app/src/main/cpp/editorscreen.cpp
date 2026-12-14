#include "editorscreen.h"
#include <QHBoxLayout>
#include <QLabel>
#include <QList>
#include <QEvent>
#include <QMenu>
#include <QMouseEvent>
#include <QTimer>
#include <QPainter>
#include <QPolygonF>
#include <QPushButton>
#include <QScrollArea>
#include <QToolButton>
#include <QVBoxLayout>
#include <QVector>
#include <QtMath>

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

// ---------- Timeline com camadas esticáveis ----------
// Como usar:
//  - Toque numa camada para selecionar.
//  - Arraste as bordas (alças brancas) para ESTICAR ou encolher.
//  - Arraste o meio da camada para MOVER.
//  - Arraste o fundo vazio para rolar o tempo.
//  - Toque duas vezes numa camada selecionada para criar/remover um keyframe na linha vermelha.
class TimelineWidget : public QWidget {
public:
    struct Layer {
        QString name;
        QColor color;
        double start;          // segundos
        double dur;            // segundos
        QVector<double> keys;  // tempos dos keyframes (segundos)
    };

    explicit TimelineWidget(QWidget *parent = nullptr) : QWidget(parent) {
        setMinimumHeight(190);
        addLayer(QString::fromUtf8("Vídeo"), QColor("#3b6cff"), 0.0, 6.0, {1.0, 3.0});
        addLayer(QString::fromUtf8("Nulo"), QColor("#8e8e93"), 0.0, 4.0, {});
        addLayer(QString::fromUtf8("Ajuste"), QColor("#b455ff"), 1.0, 4.0, {2.0});
        addLayer(QString::fromUtf8("Texto"), QColor("#ff9f0a"), 2.0, 3.0, {});
    }

protected:
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.setRenderHint(QPainter::Antialiasing, true);
        p.fillRect(rect(), QColor("#0b0d1a"));

        // Camadas
        for (int i = 0; i < m_layers.size(); ++i) {
            const Layer &l = m_layers[i];
            const QRectF r = layerRect(i);
            const bool sel = (i == m_sel);

            p.setPen(Qt::NoPen);
            p.setBrush(l.color.darker(sel ? 100 : 140));
            p.drawRoundedRect(r, 6, 6);

            if (sel) {
                p.setPen(QPen(Qt::white, 2));
                p.setBrush(Qt::NoBrush);
                p.drawRoundedRect(r, 6, 6);
                // alças de esticar
                p.setPen(Qt::NoPen);
                p.setBrush(Qt::white);
                p.drawRoundedRect(QRectF(r.left() + 2, r.top() + 6, 6, r.height() - 12), 3, 3);
                p.drawRoundedRect(QRectF(r.right() - 8, r.top() + 6, 6, r.height() - 12), 3, 3);
            }

            // nome
            p.save();
            p.setClipRect(r);
            p.setPen(Qt::white);
            p.drawText(r.adjusted(14, 0, -14, 0), Qt::AlignVCenter | Qt::AlignLeft, l.name);
            p.restore();

            // keyframes (losangos)
            for (double k : l.keys) {
                if (k < l.start || k > l.start + l.dur) continue;
                const double x = xOf(k);
                const double cy = r.center().y();
                QPolygonF d;
                d << QPointF(x, cy - 7) << QPointF(x + 7, cy) << QPointF(x, cy + 7) << QPointF(x - 7, cy);
                p.setPen(QPen(QColor("#0b0d1a"), 1));
                p.setBrush(QColor("#ffd60a"));
                p.drawPolygon(d);
            }
        }

        // Régua de tempo
        p.setPen(Qt::NoPen);
        p.fillRect(0, 0, width(), RULER, QColor("#0f1222"));
        p.setPen(QColor("#9aa3c0"));
        const int first = qMax(0, int(qFloor(tOf(0))));
        const int last = int(qCeil(tOf(width())));
        for (int s = first; s <= last; ++s) {
            const double x = xOf(s);
            p.drawLine(QPointF(x, RULER - 6), QPointF(x, RULER));
            p.drawText(QRectF(x + 3, 0, 50, RULER - 4), Qt::AlignVCenter | Qt::AlignLeft, timeText(s));
        }

        // Linha vermelha (tempo atual) no centro
        p.setPen(QPen(QColor("#ff3b30"), 2));
        p.drawLine(width() / 2, RULER, width() / 2, height());
        p.setPen(Qt::white);
        p.drawText(QRect(width() / 2 + 6, height() - 20, 90, 18), Qt::AlignLeft | Qt::AlignVCenter,
                   timeText(m_time));
    }

    void mousePressEvent(QMouseEvent *e) override {
        const QPointF pos = e->pos();
        m_pressX = pos.x();
        m_origTime = m_time;
        m_mode = Pan;
        m_sel = -1;

        for (int i = m_layers.size() - 1; i >= 0; --i) {
            const QRectF r = layerRect(i);
            if (!r.contains(pos)) continue;
            m_sel = i;
            m_origStart = m_layers[i].start;
            m_origDur = m_layers[i].dur;
            const double edge = qMin(double(EDGE), r.width() / 3.0);
            if (pos.x() < r.left() + edge) m_mode = ResizeL;
            else if (pos.x() > r.right() - edge) m_mode = ResizeR;
            else m_mode = Move;
            break;
        }
        update();
    }

    void mouseMoveEvent(QMouseEvent *e) override {
        const double dx = (e->pos().x() - m_pressX) / m_pps;
        if (m_mode == Pan) {
            m_time = qMax(0.0, m_origTime - dx);
        } else if (m_sel >= 0) {
            Layer &l = m_layers[m_sel];
            const double end = m_origStart + m_origDur;
            if (m_mode == Move) {
                l.start = qMax(0.0, snap(m_origStart + dx));
            } else if (m_mode == ResizeR) {
                l.dur = qMax(MIN_DUR, snap(m_origDur + dx));
            } else if (m_mode == ResizeL) {
                double ns = snap(m_origStart + dx);
                ns = qBound(0.0, ns, end - MIN_DUR);
                l.start = ns;
                l.dur = end - ns;
            }
        }
        update();
    }

    void mouseReleaseEvent(QMouseEvent *) override { m_mode = None; }

    void mouseDoubleClickEvent(QMouseEvent *) override {
        if (m_sel < 0) return;
        Layer &l = m_layers[m_sel];
        if (m_time < l.start || m_time > l.start + l.dur) return;
        for (int i = 0; i < l.keys.size(); ++i) {
            if (qAbs(l.keys[i] - m_time) < 0.1) {   // já existe: remove
                l.keys.remove(i);
                update();
                return;
            }
        }
        l.keys.append(m_time);
        update();
    }

private:
    enum Mode { None, Pan, Move, ResizeL, ResizeR };
    enum { RULER = 24, ROWH = 34, GAP = 4, EDGE = 24 };
    static constexpr double MIN_DUR = 0.2;

    void addLayer(const QString &n, const QColor &c, double s, double d, const QVector<double> &k) {
        Layer l;
        l.name = n;
        l.color = c;
        l.start = s;
        l.dur = d;
        l.keys = k;
        m_layers.append(l);
    }
    double xOf(double t) const { return width() / 2.0 + (t - m_time) * m_pps; }
    double tOf(double x) const { return m_time + (x - width() / 2.0) / m_pps; }
    static double snap(double v) { return qRound(v * 10.0) / 10.0; }
    QRectF layerRect(int i) const {
        const Layer &l = m_layers[i];
        return QRectF(xOf(l.start), RULER + 4 + i * (ROWH + GAP), l.dur * m_pps, ROWH);
    }
    static QString timeText(double t) {
        const int s = int(t);
        return QString("%1:%2").arg(s / 60, 2, 10, QChar('0')).arg(s % 60, 2, 10, QChar('0'));
    }

    QVector<Layer> m_layers;
    double m_pps = 80.0;       // pixels por segundo (zoom)
    double m_time = 0.0;       // tempo atual (linha vermelha)
    int m_sel = -1;
    Mode m_mode = None;
    double m_pressX = 0, m_origTime = 0, m_origStart = 0, m_origDur = 0;
};

// ---------- Assistente Tools (botão flutuante) ----------
// Toque: abre o menu de ferramentas. Arraste: move o botão pela tela (gruda na borda).
class FloatingTools : public QToolButton {
public:
    explicit FloatingTools(QWidget *parent) : QToolButton(parent) {
        setText(QString::fromUtf8("🛠"));
        setFixedSize(64, 64);
        setStyleSheet("QToolButton{background:#00e676;color:#0b0d1a;border:0;"
                      "border-radius:32px;font-size:28px;padding:0;}");
        parent->installEventFilter(this);   // para acompanhar o tamanho da tela
        move(qMax(0, parent->width() - 80), qMax(0, parent->height() / 2));
        raise();
        show();
    }

protected:
    bool eventFilter(QObject *o, QEvent *e) override {
        if (o == parentWidget() && e->type() == QEvent::Resize) {
            place(pos());
            raise();
        }
        return QToolButton::eventFilter(o, e);
    }
    void mousePressEvent(QMouseEvent *e) override {
        m_grab = e->pos();
        m_pressParent = mapToParent(e->pos());
        m_moved = false;
    }
    void mouseMoveEvent(QMouseEvent *e) override {
        const QPoint pp = mapToParent(e->pos());
        if (!m_moved && (pp - m_pressParent).manhattanLength() > 10) m_moved = true;
        if (m_moved) place(pp - m_grab);
    }
    void mouseReleaseEvent(QMouseEvent *) override {
        if (!m_moved) {
            openMenu();
            return;
        }
        // gruda na borda mais próxima (esquerda ou direita)
        const bool left = (x() + width() / 2) < parentWidget()->width() / 2;
        place(QPoint(left ? 8 : parentWidget()->width() - width() - 8, y()));
    }

private:
    void place(QPoint p) {
        QWidget *par = parentWidget();
        p.setX(qBound(0, p.x(), qMax(0, par->width() - width())));
        p.setY(qBound(0, p.y(), qMax(0, par->height() - height())));
        move(p);
    }

    void openMenu() {
        QMenu menu(this);
        menu.setStyleSheet(
            "QMenu{background:#121629;color:white;border:1px solid #252d52;padding:6px;}"
            "QMenu::item{padding:14px 28px;font-size:16px;}"
            "QMenu::item:selected{background:#252d52;}");
        // Para criar uma ferramenta nova, adicione uma linha aqui:
        const QStringList items = {"Reverse (inverter vídeo)", "Otimizar edição",
                                   "Twixtor (câmera lenta)", "Limpar cache"};
        for (const QString &t : items) menu.addAction(t);

        const bool above = y() > parentWidget()->height() / 2;   // abre pra cima ou pra baixo
        const QPoint gp = above ? mapToGlobal(QPoint(0, -menu.sizeHint().height()))
                                : mapToGlobal(QPoint(0, height()));
        QAction *a = menu.exec(gp);
        if (a) runTool(a->text());
    }

    // PONTO DE LIGAÇÃO: aqui entra o código real de cada ferramenta (Reverse, Otimizar, etc).
    void runTool(const QString &name) {
        toast(name + QString::fromUtf8(" – em breve"));
    }

    void toast(const QString &msg) {
        auto *l = new QLabel(msg, parentWidget());
        l->setStyleSheet("background:#252d52;color:white;padding:12px 18px;"
                         "border-radius:12px;font-size:15px;");
        l->adjustSize();
        l->move((parentWidget()->width() - l->width()) / 2, parentWidget()->height() - 170);
        l->show();
        l->raise();
        QTimer::singleShot(1800, l, &QLabel::deleteLater);
    }

    QPoint m_grab, m_pressParent;
    bool m_moved = false;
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

    // Botão flutuante Tools (fica por cima de tudo)
    new FloatingTools(this);
}

void EditorScreen::openProject(const QVariantMap &p) {
    m_title->setText(p.value("name").toString());
    m_preview->setProject(p.value("resolution", "1080x1920").toString(),
                          QColor(p.value("background", "#000000").toString()));
}
