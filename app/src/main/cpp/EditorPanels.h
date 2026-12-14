
#pragma once
// EditorPanels.h - painéis do editor (só este arquivo, sem mexer no CMake).
//  - AddPanel     : menu "Adicionar" (Vídeo, Imagem, Áudio, Forma, Texto...)
//  - PresetsPanel : presets de efeitos animados, com prévia usando a SUA foto
//  - CurvePanel   : gráfico de curva (bezier) dos keyframes, arrastando as alças
//  - BottomDock   : barra de baixo + painel que abre/fecha (estilo Alight Motion)

#include <QFrame>
#include <QGridLayout>
#include <QHBoxLayout>
#include <QHideEvent>
#include <QImage>
#include <QLabel>
#include <QLineF>
#include <QLinearGradient>
#include <QList>
#include <QMouseEvent>
#include <QPainter>
#include <QPainterPath>
#include <QPushButton>
#include <QRadialGradient>
#include <QScrollArea>
#include <QScroller>
#include <QShowEvent>
#include <QStackedWidget>
#include <QString>
#include <QStringList>
#include <QTimer>
#include <QToolButton>
#include <QVBoxLayout>
#include <QWidget>
#include <QtMath>
#include <functional>

inline QString T8(const char *s) { return QString::fromUtf8(s); }

// Deixa uma área de rolagem arrastável com o dedo
inline void enableTouchScroll(QScrollArea *s) {
    QScroller::grabGesture(s->viewport(), QScroller::LeftMouseButtonGesture);
}

// Aviso rápido na tela
inline void showToast(QWidget *parent, const QString &msg) {
    auto *l = new QLabel(msg, parent);
    l->setStyleSheet("background:#252d52;color:white;padding:12px 18px;"
                     "border-radius:12px;font-size:15px;");
    l->adjustSize();
    l->move((parent->width() - l->width()) / 2, parent->height() - 270);
    l->show();
    l->raise();
    QTimer::singleShot(1800, l, &QLabel::deleteLater);
}

// =====================================================================
//  Efeitos (presets)
// =====================================================================
struct PresetInfo {
    QString id;
    QString name;
    QString category;
};

namespace PresetEngine {

// Para criar um preset novo: adicione aqui e depois um "if" em apply().
inline QList<PresetInfo> all() {
    return {
        {"shake", "Tremer", "Movimento"},
        {"zoom", "Zoom Pulso", "Movimento"},
        {"spin", "Girar", "Movimento"},
        {"slide", "Deslizar", "Movimento"},
        {"fade", "Fade", "Movimento"},
        {"mirror", "Espelho", "Movimento"},
        {"glitch", "Glitch RGB", "Glitch"},
        {"pixel", "Pixelar", "Glitch"},
        {"flash", "Flash", "Glitch"},
        {"blur", "Desfoque", "Blur"},
        {"zoomblur", "Zoom Blur", "Blur"},
        {"bw", "Preto e Branco", "Cor"},
        {"invert", "Inverter", "Cor"},
        {"vignette", "Vinheta", "Cor"}};
}

inline QString nameOf(const QString &id) {
    for (const PresetInfo &p : all())
        if (p.id == id) return p.name;
    return id;
}

// t vai de 0 a 1 (progresso da animação)
inline QImage apply(const QImage &srcIn, const QString &id, double t) {
    const double PI = 3.14159265358979;
    const QImage src = srcIn.convertToFormat(QImage::Format_ARGB32_Premultiplied);
    const int w = src.width();
    const int h = src.height();
    const double pulse = 0.5 - 0.5 * qCos(2.0 * PI * t);

    if (id == "glitch") {
        const QImage s = src.convertToFormat(QImage::Format_ARGB32);
        QImage o(w, h, QImage::Format_ARGB32);
        const double amp = w * 0.05 * (0.2 + 0.8 * qAbs(qSin(t * 12.0)));
        for (int y = 0; y < h; ++y) {
            const QRgb *in = reinterpret_cast<const QRgb *>(s.constScanLine(y));
            QRgb *dst = reinterpret_cast<QRgb *>(o.scanLine(y));
            const int j = int(amp * qSin(y * 0.35 + t * 50.0));
            const int rs = int(amp * 0.6) + j;
            for (int x = 0; x < w; ++x) {
                const int xr = qBound(0, x + rs, w - 1);
                const int xg = qBound(0, x + j, w - 1);
                const int xb = qBound(0, x - rs, w - 1);
                dst[x] = qRgba(qRed(in[xr]), qGreen(in[xg]), qBlue(in[xb]), 255);
            }
        }
        return o;
    }
    if (id == "pixel") {
        const int blk = 2 + int(16.0 * pulse);
        return src.scaled(qMax(4, w / blk), qMax(4, h / blk), Qt::IgnoreAspectRatio, Qt::FastTransformation)
            .scaled(w, h, Qt::IgnoreAspectRatio, Qt::FastTransformation);
    }

    QImage out(w, h, QImage::Format_ARGB32_Premultiplied);
    out.fill(Qt::black);
    QPainter p(&out);
    p.setRenderHint(QPainter::SmoothPixmapTransform, true);

    // desenha a imagem com deslocamento, zoom e rotação (a partir do centro)
    auto draw = [&](double dx, double dy, double k, double rot) {
        p.save();
        p.translate(w / 2.0 + dx, h / 2.0 + dy);
        p.rotate(rot);
        p.scale(k, k);
        p.translate(-w / 2.0, -h / 2.0);
        p.drawImage(0, 0, src);
        p.restore();
    };

    if (id == "shake") {
        draw(qSin(t * 60.0) * w * 0.03, qCos(t * 47.0) * h * 0.03, 1.1, qSin(t * 38.0) * 2.0);
    } else if (id == "zoom") {
        draw(0, 0, 1.0 + 0.25 * pulse, 0);
    } else if (id == "spin") {
        draw(0, 0, 1.25, t * 360.0);
    } else if (id == "slide") {
        draw((0.5 - t) * w * 0.5, 0, 1.3, 0);
    } else if (id == "fade") {
        draw(0, 0, 1, 0);
        p.fillRect(out.rect(), QColor(0, 0, 0, int(255 * pulse)));
    } else if (id == "mirror") {
        const QImage flipped = src.mirrored(true, false);
        p.drawImage(QRect(0, 0, w / 2, h), src, QRect(0, 0, w / 2, h));
        p.drawImage(QRect(w / 2, 0, w - w / 2, h), flipped, QRect(w / 2, 0, w - w / 2, h));
    } else if (id == "flash") {
        draw(0, 0, 1, 0);
        const double f = (1.0 - t);
        p.fillRect(out.rect(), QColor(255, 255, 255, int(255 * f * f * f)));
    } else if (id == "blur") {
        const double k = 1.0 + 10.0 * pulse;
        const QImage small = src.scaled(qMax(4, int(w / k)), qMax(4, int(h / k)),
                                        Qt::IgnoreAspectRatio, Qt::SmoothTransformation);
        p.drawImage(QRect(0, 0, w, h), small);
    } else if (id == "zoomblur") {
        draw(0, 0, 1, 0);
        for (int i = 1; i <= 5; ++i) {
            p.setOpacity(0.28);
            draw(0, 0, 1.0 + i * 0.035 * (0.3 + pulse), 0);
        }
        p.setOpacity(1.0);
    } else if (id == "bw") {
        const QImage gray = src.convertToFormat(QImage::Format_Grayscale8)
                                .convertToFormat(QImage::Format_ARGB32_Premultiplied);
        p.drawImage(0, 0, src);
        p.setOpacity(pulse);
        p.drawImage(0, 0, gray);
        p.setOpacity(1.0);
    } else if (id == "invert") {
        QImage inv = src.convertToFormat(QImage::Format_ARGB32);
        inv.invertPixels();
        p.drawImage(0, 0, src);
        p.setOpacity(pulse);
        p.drawImage(0, 0, inv.convertToFormat(QImage::Format_ARGB32_Premultiplied));
        p.setOpacity(1.0);
    } else if (id == "vignette") {
        draw(0, 0, 1, 0);
        QRadialGradient g(w / 2.0, h / 2.0, qMax(w, h) * 0.75);
        g.setColorAt(0.35, QColor(0, 0, 0, 0));
        g.setColorAt(1.0, QColor(0, 0, 0, int(120 + 120 * pulse)));
        p.fillRect(out.rect(), g);
    } else {
        draw(0, 0, 1, 0);
    }
    p.end();
    return out;
}

}  // namespace PresetEngine

// Cartão de um preset (com prévia animada)
class PresetCard : public QWidget {
public:
    std::function<void(const QString &)> onTap;

    explicit PresetCard(const PresetInfo &info, QWidget *parent = nullptr)
        : QWidget(parent), m_info(info) {
        setFixedSize(104, 132);
    }
    QString id() const { return m_info.id; }
    void setSource(const QImage *src) { m_src = src; }
    void setT(double t) { m_t = t; update(); }
    void setSelected(bool s) { m_sel = s; update(); }

protected:
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.setRenderHint(QPainter::Antialiasing, true);
        const QRectF card = QRectF(rect()).adjusted(3, 3, -3, -3);
        p.setPen(Qt::NoPen);
        p.setBrush(QColor("#121629"));
        p.drawRoundedRect(card, 12, 12);

        const QRectF ir(card.left() + 6, card.top() + 6, card.width() - 12, card.width() - 12);
        if (m_src && !m_src->isNull()) {
            QPainterPath clip;
            clip.addRoundedRect(ir, 8, 8);
            p.save();
            p.setClipPath(clip);
            p.drawImage(ir, PresetEngine::apply(*m_src, m_info.id, m_t));
            p.restore();
        }
        p.setPen(Qt::white);
        QFont f = font();
        f.setPixelSize(13);
        p.setFont(f);
        p.drawText(QRectF(card.left(), ir.bottom() + 2, card.width(), card.bottom() - ir.bottom() - 2),
                   Qt::AlignCenter, m_info.name);
        if (m_sel) {
            p.setPen(QPen(QColor("#00e676"), 2));
            p.setBrush(Qt::NoBrush);
            p.drawRoundedRect(card, 12, 12);
        }
    }
    void mouseReleaseEvent(QMouseEvent *e) override {
        if (onTap && rect().contains(e->pos())) onTap(m_info.id);
    }

private:
    PresetInfo m_info;
    const QImage *m_src = nullptr;
    double m_t = 0.0;
    bool m_sel = false;
};

// Painel de presets
// A foto de prévia é lida de: app/src/main/assets/sample.jpg
class PresetsPanel : public QWidget {
public:
    std::function<void(const QString &)> onPick;

    explicit PresetsPanel(QWidget *parent = nullptr) : QWidget(parent) {
        loadSample();

        auto *lay = new QVBoxLayout(this);
        lay->setContentsMargins(0, 6, 0, 0);
        lay->setSpacing(4);

        auto *cats = new QHBoxLayout;
        cats->setContentsMargins(8, 0, 8, 0);
        const QStringList names = {"Todos", "Movimento", "Glitch", "Blur", "Cor"};
        for (const QString &n : names) {
            auto *b = new QPushButton(n);
            b->setStyleSheet("QPushButton{color:#d6dbf0;background:#121629;border:0;"
                             "border-radius:14px;padding:8px 16px;font-size:14px;}");
            QObject::connect(b, &QPushButton::clicked, this, [this, n] { rebuild(n); });
            cats->addWidget(b);
        }
        cats->addStretch(1);
        lay->addLayout(cats);

        m_scroll = new QScrollArea;
        m_scroll->setWidgetResizable(true);
        m_scroll->setFrameShape(QFrame::NoFrame);
        m_scroll->setVerticalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
        m_scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
        m_host = new QWidget;
        m_hostLay = new QHBoxLayout(m_host);
        m_hostLay->setContentsMargins(8, 4, 8, 4);
        m_hostLay->setSpacing(4);
        m_scroll->setWidget(m_host);
        lay->addWidget(m_scroll, 1);
        enableTouchScroll(m_scroll);

        rebuild("Todos");

        m_timer.setInterval(90);
        QObject::connect(&m_timer, &QTimer::timeout, this, [this] {
            m_t += 0.05;
            if (m_t >= 1.0) m_t -= 1.0;
            for (PresetCard *c : m_cards) c->setT(m_t);
        });
    }

    void setSampleImage(const QImage &img) {
        makeThumb(img);
        for (PresetCard *c : m_cards) c->update();
    }

protected:
    void showEvent(QShowEvent *e) override {
        m_timer.start();
        QWidget::showEvent(e);
    }
    void hideEvent(QHideEvent *e) override {
        m_timer.stop();
        QWidget::hideEvent(e);
    }

private:
    void loadSample() {
        QImage img;
        const QStringList paths = {"assets:/sample.jpg", ":/sample.jpg"};
        for (const QString &p : paths)
            if (img.load(p)) break;
        if (img.isNull()) {   // sem foto: usa um degradê para o app não quebrar
            img = QImage(160, 160, QImage::Format_ARGB32);
            QLinearGradient g(0, 0, 160, 160);
            g.setColorAt(0, QColor("#3b6cff"));
            g.setColorAt(1, QColor("#ff3b30"));
            QPainter p(&img);
            p.fillRect(img.rect(), g);
            p.setPen(Qt::white);
            p.drawText(img.rect(), Qt::AlignCenter, "FOTO");
        }
        makeThumb(img);
    }
    void makeThumb(const QImage &img) {
        const int side = qMin(img.width(), img.height());
        m_thumb = img.copy((img.width() - side) / 2, (img.height() - side) / 2, side, side)
                      .scaled(120, 120, Qt::KeepAspectRatio, Qt::SmoothTransformation);
    }
    void rebuild(const QString &cat) {
        while (QLayoutItem *it = m_hostLay->takeAt(0)) {
            delete it->widget();
            delete it;
        }
        m_cards.clear();
        for (const PresetInfo &pi : PresetEngine::all()) {
            if (cat != "Todos" && pi.category != cat) continue;
            auto *c = new PresetCard(pi);
            c->setSource(&m_thumb);
            c->setSelected(pi.id == m_selected);
            c->onTap = [this](const QString &id) {
                m_selected = id;
                for (PresetCard *x : m_cards) x->setSelected(x->id() == id);
                if (onPick) onPick(id);
            };
            m_hostLay->addWidget(c);
            m_cards.append(c);
        }
        m_hostLay->addStretch(1);
    }

    QImage m_thumb;
    QScrollArea *m_scroll = nullptr;
    QWidget *m_host = nullptr;
    QHBoxLayout *m_hostLay = nullptr;
    QList<PresetCard *> m_cards;
    QTimer m_timer;
    QString m_selected;
    double m_t = 0.0;
};

// =====================================================================
//  Gráfico de curva dos keyframes
// =====================================================================
class CurvePlot : public QWidget {
public:
    std::function<void()> onChange;

    explicit CurvePlot(QWidget *parent = nullptr) : QWidget(parent) {
        setMinimumHeight(140);
        m_timer.setInterval(30);
        QObject::connect(&m_timer, &QTimer::timeout, this, [this] {
            m_time += 0.012;
            if (m_time > 1.35) m_time = 0.0;
            update();
        });
    }
    void setCurve(double a, double b, double c, double d) {
        m_c[0] = a; m_c[1] = b; m_c[2] = c; m_c[3] = d;
        update();
    }
    double c(int i) const { return m_c[i]; }

protected:
    void showEvent(QShowEvent *e) override {
        m_timer.start();
        QWidget::showEvent(e);
    }
    void hideEvent(QHideEvent *e) override {
        m_timer.stop();
        QWidget::hideEvent(e);
    }
    void paintEvent(QPaintEvent *) override {
        QPainter p(this);
        p.setRenderHint(QPainter::Antialiasing, true);
        p.fillRect(rect(), QColor("#0b0d1a"));
        const QRectF pr = plotRect();

        p.setPen(QPen(QColor("#1d2340"), 1));
        for (int i = 0; i <= 4; ++i) {
            const double gx = pr.left() + pr.width() * i / 4.0;
            const double gy = pr.top() + pr.height() * i / 4.0;
            p.drawLine(QPointF(gx, pr.top()), QPointF(gx, pr.bottom()));
            p.drawLine(QPointF(pr.left(), gy), QPointF(pr.right(), gy));
        }
        p.setPen(QPen(QColor("#3a4060"), 1, Qt::DashLine));
        p.setBrush(Qt::NoBrush);
        p.drawRect(QRectF(map(0, 1), map(1, 0)));

        const QPointF P0 = map(0, 0), P1 = map(m_c[0], m_c[1]);
        const QPointF P2 = map(m_c[2], m_c[3]), P3 = map(1, 1);
        p.setPen(QPen(QColor("#5a6390"), 1.5));
        p.drawLine(P0, P1);
        p.drawLine(P3, P2);

        QPainterPath path;
        path.moveTo(P0);
        path.cubicTo(P1, P2, P3);
        p.setPen(QPen(QColor("#00e676"), 3));
        p.drawPath(path);

        // bolinha animada mostrando o movimento da curva
        const double tm = qMin(1.0, m_time);
        p.setPen(Qt::NoPen);
        p.setBrush(Qt::white);
        p.drawEllipse(map(tm, valueAt(tm)), 6, 6);

        p.setBrush(QColor("#ffd60a"));
        p.drawEllipse(P1, 11, 11);
        p.setBrush(QColor("#ff9f0a"));
        p.drawEllipse(P2, 11, 11);
    }
    void mousePressEvent(QMouseEvent *e) override {
        const QPointF pos = e->pos();
        const double d1 = QLineF(pos, map(m_c[0], m_c[1])).length();
        const double d2 = QLineF(pos, map(m_c[2], m_c[3])).length();
        m_drag = (d1 < d2) ? 1 : 2;
        if (qMin(d1, d2) > 48) m_drag = 0;
        if (m_drag) moveHandle(pos);
    }
    void mouseMoveEvent(QMouseEvent *e) override {
        if (m_drag) moveHandle(e->pos());
    }
    void mouseReleaseEvent(QMouseEvent *) override { m_drag = 0; }

private:
    static double lo() { return -0.5; }
    static double hi() { return 1.5; }
    QRectF plotRect() const { return QRectF(20, 12, width() - 40, height() - 24); }
    QPointF map(double x, double y) const {
        const QRectF pr = plotRect();
        return QPointF(pr.left() + x * pr.width(),
                       pr.bottom() - (y - lo()) / (hi() - lo()) * pr.height());
    }
    void moveHandle(const QPointF &pos) {
        const QRectF pr = plotRect();
        const double x = qBound(0.0, (pos.x() - pr.left()) / pr.width(), 1.0);
        const double y = qBound(lo(), lo() + (pr.bottom() - pos.y()) / pr.height() * (hi() - lo()), hi());
        if (m_drag == 1) { m_c[0] = x; m_c[1] = y; }
        else { m_c[2] = x; m_c[3] = y; }
        update();
        if (onChange) onChange();
    }
    static double bez(double p0, double p1, double p2, double p3, double u) {
        const double v = 1.0 - u;
        return v * v * v * p0 + 3 * v * v * u * p1 + 3 * v * u * u * p2 + u * u * u * p3;
    }
    double valueAt(double time) const {
        double a = 0.0, b = 1.0, u = 0.5;
        for (int i = 0; i < 24; ++i) {
            u = (a + b) / 2.0;
            if (bez(0, m_c[0], m_c[2], 1, u) < time) a = u; else b = u;
        }
        return bez(0, m_c[1], m_c[3], 1, u);
    }

    double m_c[4] = {0.42, 0.0, 0.58, 1.0};
    double m_time = 0.0;
    int m_drag = 0;
    QTimer m_timer;
};

class CurvePanel : public QWidget {
public:
    std::function<void(double, double, double, double)> onChanged;

    explicit CurvePanel(QWidget *parent = nullptr) : QWidget(parent) {
        auto *lay = new QVBoxLayout(this);
        lay->setContentsMargins(8, 6, 8, 0);
        lay->setSpacing(4);

        struct Pre { const char *name; double a, b, c, d; };
        const QList<Pre> presets = {
            {"Linear", 0.0, 0.0, 1.0, 1.0},
            {"Suave", 0.42, 0.0, 0.58, 1.0},
            {"Entrada", 0.42, 0.0, 1.0, 1.0},
            {"Saída", 0.0, 0.0, 0.58, 1.0},
            {"Mola", 0.34, 1.56, 0.64, 1.0}};
        auto *row = new QHBoxLayout;
        for (const Pre &pr : presets) {
            auto *b = new QPushButton(T8(pr.name));
            b->setStyleSheet("QPushButton{color:#d6dbf0;background:#121629;border:0;"
                             "border-radius:14px;padding:8px 14px;font-size:14px;}");
            const double a = pr.a, bb = pr.b, c = pr.c, d = pr.d;
            QObject::connect(b, &QPushButton::clicked, this, [this, a, bb, c, d] {
                setCurve(a, bb, c, d);
                fire();
            });
            row->addWidget(b);
        }
        row->addStretch(1);
        lay->addLayout(row);

        m_plot = new CurvePlot;
        m_plot->onChange = [this] { updateLabel(); fire(); };
        lay->addWidget(m_plot, 1);

        m_label = new QLabel;
        m_label->setStyleSheet("color:#9aa3c0;font-size:13px;font-weight:normal;");
        lay->addWidget(m_label);
        setCurve(0.42, 0.0, 0.58, 1.0);
    }
    // não dispara onChanged (usado ao trocar de camada)
    void setCurve(double a, double b, double c, double d) {
        m_plot->setCurve(a, b, c, d);
        updateLabel();
    }

private:
    void fire() {
        if (onChanged) onChanged(m_plot->c(0), m_plot->c(1), m_plot->c(2), m_plot->c(3));
    }
    void updateLabel() {
        m_label->setText(QString("cubic-bezier(%1, %2, %3, %4)")
                             .arg(m_plot->c(0), 0, 'f', 2).arg(m_plot->c(1), 0, 'f', 2)
                             .arg(m_plot->c(2), 0, 'f', 2).arg(m_plot->c(3), 0, 'f', 2));
    }
    CurvePlot *m_plot = nullptr;
    QLabel *m_label = nullptr;
};

// =====================================================================
//  Menu "Adicionar" (estilo Alight Motion)
// =====================================================================
cla
