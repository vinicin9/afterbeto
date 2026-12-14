#include "editorscreen.h"
#include "EditorPanels.h"
#include "ToolsAssistant.h"
#include <QEvent>
#include <QFileDialog>
#include <QFileInfo>
#include <QHBoxLayout>
#include <QLabel>
#include <QList>
#include <QMenu>
#include <QMouseEvent>
#include <QPainter>
#include <QPolygonF>
#include <QTimer>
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
//  - Toque numa camada: seleciona.
//  - Arraste as alças brancas das pontas: ESTICA/encolhe (todas as camadas).
//  - Arraste o meio: MOVE.  Arraste o fundo: rola (tempo e camadas).
//  - Dois toques numa camada selecionada: cria/remove keyframe e abre o Gráfico.
class TimelineWidget : public QWidget {
public:
    struct Layer {
        QString name;
        QColor color;
        double start;
        double dur;
        QVector<double> keys;
        QStringList fx;
        double curve[4];
    };

    std::function<void(const double *)> onSelected;   // camada selecionada (curva dela)
    std::function<void()> onKeyframeEdit;             // dois toques: abrir o gráfico

    explicit TimelineWidget(QWidget *parent = nullptr) : QWidget(parent) {
        setMinimumHeight(190);
        addLayer(QString::fromUtf8("Vídeo"), QColor("#3b6cff"), 0.0, 6.0, {1.0, 3.0});
        addLayer(QString::fromUtf8("Nulo"), QColor("#8e8e93"), 0.0, 4.0, {});
        addLayer(QString::fromUtf8("Ajuste"), QColor("#b455ff"), 1.0, 4.0, {2.0});
        addLayer(QString::fromUtf8("Texto"), QColor("#ff9f0a"), 2.0, 3.0, {});
    }

    void addLayer(const QString &n, const QColor &c, double s, double d, const QVector<double> &k) {
        Layer l;
        l.name = n;
        l.color = c;
        l.start = s;
        l.dur = d;
        l.keys = k;
        l.curve[0] = 0.42; l.curve[1] = 0.0; l.curve[2] = 0.58; l.curve[3] = 1.0;
        m_layers.append(l);
    }
    // nova camada na posição da linha vermelha, já selecionada
    void addLayerAtPlayhead(const QString &n, const QColor &c) {
        addLayer(n, c, m_time, 3.0, QVector<double>());
        m_sel = m_layers.size() - 1;
        const double need = m_layers.size() * (ROWH + GAP) + 8 - (height() - RULER);
        m_scrollY = qMax(0.0, need);
        if (onSelected) onSelected(m_layers[m_sel].curve);
        update();
    }
    bool addEffectToSelected(const QString &id) {
        if (m_sel < 0) return false;
        if (!m_layers[m_sel].fx.contains(id)) m_layers[m_sel].fx.append(id);
        update();
        return true;
    }
    void setSelectedCurve(double a, double b, double c, double d) {
        if (m_sel < 0) return;
        double *cv = m_layers[m_sel].curve;
        cv[0] = a; cv[1] = b; cv[2] = c; cv[3] = d;
    }

protected:
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.setRenderHint(QPainter::Antialiasing, true);
        p.fillRect(rect(), QColor("#0b0d1a"));

        p.save();
        p.setClipRect(QRect(0, RULER, width(), height() - RULER));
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
                p.setPen(Qt::NoPen);
                p.setBrush(Qt::white);
                p.drawRoundedRect(QRectF(r.left() + 2, r.top() + 6, 6, r.height() - 12), 3, 3);
                p.drawRoundedRect(QRectF(r.right() - 8, r.top() + 6, 6, r.height() - 12), 3, 3);
            }

            p.save();
            p.setClipRect(r);
            p.setPen(Qt::white);
            p.drawText(r.adjusted(14, 0, -14, 0), Qt::AlignVCenter | Qt::AlignLeft, l.name);
            if (!l.fx.isEmpty())
                p.drawText(r.adjusted(14, 0, -14, 0), Qt::AlignVCenter | Qt::AlignRight,
                           QString::fromUtf8("✦") + QString::number(l.fx.size()));
            p.restore();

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
        p.restore();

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

        // Linha vermelha (tempo atual)
        p.setPen(QPen(QColor("#ff3b30"), 2));
        p.drawLine(width() / 2, RULER, width() / 2, height());
        p.setPen(Qt::white);
        p.drawText(QRect(width() / 2 + 6, height() - 20, 90, 18), Qt::AlignLeft | Qt::AlignVCenter,
                   timeText(m_time));
    }

    void mousePressEvent(QMouseEvent *e) override {
        const QPointF pos = e->pos();
        m_pressX = pos.x();
        m_pressY = pos.y();
        m_origTime = m_time;
        m_origScrollY = m_scrollY;
        m_mode = Pan;
        m_sel = -1;

        if (pos.y() > RULER) {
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
        }
        if (m_sel >= 0 && onSelected) onSelected(m_layers[m_sel].curve);
        update();
    }

    void mouseMoveEvent(QMouseEvent *e) override {
        const double dx = (e->pos().x() - m_pressX) / m_pps;
        if (m_mode == Pan) {
            m_time = qMax(0.0, m_origTime - dx);
            m_scrollY = qBound(0.0, m_origScrollY - (e->pos().y() - m_pressY), maxScrollY());
        } else if (m_sel >= 0) {
            Layer &l = m_layers[m_sel];
            const double end = m_origStart + m_origDur;
            if (m_mode == Move) {
                l.start = qMax(0.0, snap(m_origStart + dx));
            } else if (m_mode == ResizeR) {
                l.dur = qMax(minDur(), snap(m_origDur + dx));
            } else if (m_mode == ResizeL) {
                double ns = snap(m_origStart + dx);
                ns = qBound(0.0, ns, end - minDur());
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
        bool removed = false;
        for (int i = 0; i < l.keys.size(); ++i) {
            if (qAbs(l.keys[i] - m_time) < 0.1) {
                l.keys.remove(i);
                removed = true;
                break;
            }
        }
        if (!removed) l.keys.append(m_time);
        update();
        if (onKeyframeEdit) onKeyframeEdit();
    }

private:
    enum Mode { None, Pan, Move, ResizeL, ResizeR };
    enum { RULER = 24, ROWH = 34, GAP = 4, EDGE = 24 };

    static double minDur() { return 0.2; }
    double xOf(double t) const { return width() / 2.0 + (t - m_time) * m_pps; }
    double tOf(double x) const { return m_time + (x - width() / 2.0) / m_pps; }
    static double snap(double v) { return qRound(v * 10.0) / 10.0; }
    double maxScrollY() const {
        return qMax(0.0, m_layers.size() * double(ROWH + GAP) + 8.0 - (height() - RULER));
    }
    QRectF layerRect(int i) const {
        const Layer &l = m_layers[i];
        return QRectF(xOf(l.start), RULER + 4 + i * double(ROWH + GAP) - m_scrollY, l.dur * m_pps, ROWH);
    }
    static QString timeText(double t) {
        const int s = int(t);
        return QString("%1:%2").arg(s / 60, 2, 10, QChar('0')).arg(s % 60, 2, 10, QChar('0'));
    }

    QVector<Layer> m_layers;
    double m_pps = 80.0;
    double m_time = 0.0;
    double m_scrollY = 0.0;
    int m_sel = -1;
    Mode m_mode = None;
    double m_pressX = 0, m_pressY = 0, m_origTime = 0, m_origScrollY = 0, m_origStart = 0, m_origDur = 0;
};

// ---------- Assistente Tools (botão flutuante) ----------
class FloatingTools : public QToolButton {
public:
    explicit FloatingTools(QWidget *parent) : QToolButton(parent) {
        setText(QString::fromUtf8("🛠"));
        setFixedSize(64, 64);
        setStyleSheet("QToolButton{background:#00e676;color:#0b0d1a;border:0;"
                      "border-radius:32px;font-size:28px;padding:0;}");
        parent->installEventFilter(this);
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
        const QStringList items = {"Reverse (inverter vídeo)", "Otimizar edição",
                                   "Twixtor (câmera lenta)", "Limpar cache"};
        for (const QString &t : items) menu.addAction(t);
        const bool above = y() > parentWidget()->height() / 2;
        const QPoint gp = above ? mapToGlobal(QPoint(0, -menu.sizeHint().height()))
                                : mapToGlobal(QPoint(0, height()));
        QAction *a = menu.exec(gp);
        if (a) runTool(a->text());
    }
    // PONTO DE LIGAÇÃO: aqui entra o código real de cada ferramenta.
    void runTool(const QString &name) {
        showToast(parentWidget(), name + QString::fromUtf8(" – em breve"));
    }

    QPoint m_grab, m_pressParent;
    bool m_moved = false;
};

// ---------- Nomes e cores das camadas criadas pelo menu Adicionar ----------
static QString layerName(const QString &id) {
    if (id == "video") return QString::fromUtf8("Vídeo");
    if (id == "image") return QString::fromUtf8("Imagem");
    if (id == "audio") return QString::fromUtf8("Áudio");
    if (id == "shape") return QString::fromUtf8("Forma");
    if (id == "text") return QString::fromUtf8("Texto");
    if (id == "draw") return QString::fromUtf8("Desenho");
    if (id == "adjust") return QString::fromUtf8("Ajuste");
    if (id == "null") return QString::fromUtf8("Nulo");
    return QString::fromUtf8("Câmera");
}
static QColor layerColor(const QString &id) {
    if (id == "video") return QColor("#3b6cff");
    if (id == "image") return QColor("#16a085");
    if (id == "audio") return QColor("#27ae60");
    if (id == "shape") return QColor("#e84393");
    if (id == "text") return QColor("#ff9f0a");
    if (id == "draw") return QColor("#e17055");
    if (id == "adjust") return QColor("#b455ff");
    if (id == "null") return QColor("#8e8e93");
    return QColor("#0984e3");
}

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
        b->setEnabled(i > 1);
        cl->addWidget(b);
    }
    root->addWidget(controls);

    // Timeline
    auto *timeline = new TimelineWidget;
    root->addWidget(timeline, 4);

    // Dock de baixo (Adicionar, Efeitos, Gráfico + ferramentas)
    auto *dock = new BottomDock;
    root->addWidget(dock);

    // Adicionar -> cria camada na timeline
    dock->add->onPick = [this, timeline, dock](const QString &id) {
        QString nome = layerName(id);
        if (id == "video" || id == "image" || id == "audio") {
            QString filtro = QString::fromUtf8("Áudio (*.mp3 *.wav *.aac *.m4a)");
            if (id == "video") filtro = QString::fromUtf8("Vídeos (*.mp4 *.mov *.mkv *.webm)");
            if (id == "image") filtro = QString::fromUtf8("Imagens (*.png *.jpg *.jpeg *.webp)");
            const QString f = QFileDialog::getOpenFileName(this, QString::fromUtf8("Escolher arquivo"),
                                                           QString(), filtro);
            if (f.isEmpty()) return;
            nome = QFileInfo(f).fileName();
        }
        timeline->addLayerAtPlayhead(nome, layerColor(id));
        dock->closePanel();
    };

    // Efeitos -> aplica na camada selecionada
    dock->presets->onPick = [this, timeline](const QString &id) {
        if (timeline->addEffectToSelected(id))
            showToast(this, QString::fromUtf8("Efeito aplicado: ") + PresetEngine::nameOf(id));
        else
            showToast(this, QString::fromUtf8("Toque numa camada primeiro"));
    };

    // Gráfico <-> camada selecionada
    timeline->onSelected = [dock](const double *c) { dock->curve->setCurve(c[0], c[1], c[2], c[3]); };
    dock->curve->onChanged = [timeline](double a, double b, double c, double d) {
        timeline->setSelectedCurve(a, b, c, d);
    };
    timeline->onKeyframeEdit = [dock] { dock->openPanel(2); };

    // Outras ferramentas (ligar o código real depois)
    dock->onTool = [this](const QString &name) {
        showToast(this, name + QString::fromUtf8(" – em breve"));
    };

    // Botão flutuante Tools (por cima de tudo)
    new ToolsAssistant(this);
}

void EditorScreen::openProject(const QVariantMap &p) {
    m_title->setText(p.value("name").toString());
    m_preview->setProject(p.value("resolution", "1080x1920").toString(),
                          QColor(p.value("background", "#000000").toString()));
}
