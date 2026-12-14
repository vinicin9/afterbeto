#pragma once
// ToolsAssistant.h - botão flutuante "Tools".
// Precisa do EditorPanels.h na mesma pasta.
//
// Funções:
//  - Otimizar edição      : limpa o cache do app (funciona de verdade)
//  - Pré-render Turbo     : tela com Normal/Turbo + barra de progresso
//  - Reverse com gráfico  : curva de velocidade arrastável
//  - Twixtor Normal / Pro : velocidade de 10% a 100%
//
// As 4 últimas chamam o MOTOR DE VÍDEO por meio dos "ganchos" abaixo.
// Enquanto o gancho não estiver ligado, o app avisa "motor não conectado".

#include "EditorPanels.h"
#include <QDialog>
#include <QDir>
#include <QDirIterator>
#include <QEvent>
#include <QFile>
#include <QMenu>
#include <QPointer>
#include <QProgressBar>
#include <QSlider>
#include <QStandardPaths>
#include <array>
#include <memory>

struct ToolsHooks {
    // turbo=true: máxima velocidade. progress(0..100). done() ao terminar.
    std::function<void(bool turbo, std::function<void(int)> progress, std::function<void()> done)> prerender;
    // curva bezier de velocidade do reverse
    std::function<void(double x1, double y1, double x2, double y2)> reverse;
    // pro=true: Twixtor Pro. percent: 10..100
    std::function<void(bool pro, int percent)> twixtor;
    // extra opcional ao otimizar (além de limpar o cache)
    std::function<void()> optimize;
};
inline ToolsHooks &toolsHooks() {
    static ToolsHooks h;
    return h;
}

class ToolsAssistant : public QToolButton {
public:
    explicit ToolsAssistant(QWidget *parent) : QToolButton(parent) {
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
        QAction *aOpt = menu.addAction(T8("Otimizar edição"));
        QAction *aPre = menu.addAction(T8("Pré-render Turbo"));
        QAction *aRev = menu.addAction(T8("Reverse com gráfico"));
        QAction *aTn = menu.addAction(T8("Twixtor Normal"));
        QAction *aTp = menu.addAction(T8("Twixtor Pro"));

        const bool above = y() > parentWidget()->height() / 2;
        const QPoint gp = above ? mapToGlobal(QPoint(0, -menu.sizeHint().height()))
                                : mapToGlobal(QPoint(0, height()));
        QAction *a = menu.exec(gp);
        if (!a) return;
        if (a == aOpt) optimizeEdit();
        else if (a == aPre) prerenderDialog();
        else if (a == aRev) reverseDialog();
        else if (a == aTn) twixtorDialog(false);
        else if (a == aTp) twixtorDialog(true);
    }

    // ---------- Otimizar edição (funciona de verdade: limpa o cache) ----------
    void optimizeEdit() {
        qint64 freed = 0;
        const QString dir = QStandardPaths::writableLocation(QStandardPaths::CacheLocation);
        if (!dir.isEmpty()) {
            QDirIterator it(dir, QDir::Files, QDirIterator::Subdirectories);
            while (it.hasNext()) {
                it.next();
                const qint64 sz = it.fileInfo().size();
                if (QFile::remove(it.filePath())) freed += sz;
            }
        }
        if (toolsHooks().optimize) toolsHooks().optimize();
        showToast(parentWidget(),
                  T8("Edição otimizada: ") + QString::number(freed / 1048576.0, 'f', 1) + " MB liberados");
    }

    // ---------- Janelas ----------
    static QString btnCss() {
        return "QPushButton{color:#d6dbf0;background:#121629;border:0;border-radius:14px;"
               "padding:12px 18px;font-size:15px;}"
               "QPushButton:checked{background:#00e676;color:#0b0d1a;}";
    }
    QDialog *newDialog(const QString &title) {
        auto *d = new QDialog(parentWidget());
        d->setAttribute(Qt::WA_DeleteOnClose);
        d->setModal(true);
        d->setWindowTitle(title);
        d->setMinimumWidth(qMax(300, int(parentWidget()->width() * 0.9)));
        d->setStyleSheet("QDialog{background:#0f1222;}"
                         "QLabel{color:#d6dbf0;font-size:15px;font-weight:normal;}");
        auto *lay = new QVBoxLayout(d);
        lay->setSpacing(10);
        auto *t = new QLabel(title);
        t->setStyleSheet("color:white;font-size:20px;font-weight:bold;");
        lay->addWidget(t);
        return d;
    }
    static QVBoxLayout *layOf(QDialog *d) { return static_cast<QVBoxLayout *>(d->layout()); }

    // ---------- Pré-render ----------
    void prerenderDialog() {
        QDialog *d = newDialog(T8("Pré-render da edição completa"));
        QVBoxLayout *l = layOf(d);

        auto *row = new QHBoxLayout;
        auto *normal = new QPushButton(T8("Normal"));
        auto *turbo = new QPushButton(T8("⚡ Turbo"));
        for (QPushButton *b : {normal, turbo}) {
            b->setCheckable(true);
            b->setStyleSheet(btnCss());
            row->addWidget(b);
        }
        turbo->setChecked(true);
        QObject::connect(normal, &QPushButton::clicked, d, [normal, turbo] {
            normal->setChecked(true);
            turbo->setChecked(false);
        });
        QObject::connect(turbo, &QPushButton::clicked, d, [normal, turbo] {
            turbo->setChecked(true);
            normal->setChecked(false);
        });
        l->addLayout(row);
        l->addWidget(new QLabel(T8("Turbo = máxima velocidade. Normal = máxima qualidade.")));

        auto *bar = new QProgressBar;
        bar->setRange(0, 100);
        bar->setValue(0);
        l->addWidget(bar);
        auto *status = new QLabel;
        l->addWidget(status);

        auto *start = new QPushButton(T8("Iniciar pré-render"));
        start->setStyleSheet("QPushButton{background:#00e676;color:#0b0d1a;border:0;border-radius:14px;"
                             "padding:14px;font-size:16px;font-weight:bold;}");
        l->addWidget(start);
        auto *close = new QPushButton(T8("Fechar"));
        close->setStyleSheet(btnCss());
        QObject::connect(close, &QPushButton::clicked, d, &QDialog::reject);
        l->addWidget(close);

        QPointer<QProgressBar> pBar(bar);
        QPointer<QLabel> pSt(status);
        QObject::connect(start, &QPushButton::clicked, d, [turbo, pBar, pSt] {
            if (!toolsHooks().prerender) {
                pSt->setText(T8("Motor de render não conectado."));
                return;
            }
            pSt->setText(T8("Renderizando..."));
            toolsHooks().prerender(
                turbo->isChecked(),
                [pBar](int pct) { if (pBar) pBar->setValue(pct); },
                [pSt] { if (pSt) pSt->setText(T8("Pré-render concluído!")); });
        });
        d->show();
    }

    // ---------- Reverse com gráfico ----------
    void reverseDialog() {
        QDialog *d = newDialog(T8("Reverse com gráfico"));
        QVBoxLayout *l = layOf(d);
        auto *info = new QLabel(T8("Arraste as alças para definir como a velocidade muda no reverse."));
        info->setWordWrap(true);
        l->addWidget(info);

        auto *panel = new CurvePanel;
        panel->setMinimumHeight(230);
        auto cv = std::make_shared<std::array<double, 4>>(std::array<double, 4>{{0.42, 0.0, 0.58, 1.0}});
        panel->onChanged = [cv](double a, double b, double c, double e) {
            *cv = std::array<double, 4>{{a, b, c, e}};
        };
        l->addWidget(panel);

        auto *apply = new QPushButton(T8("Aplicar Reverse"));
        apply->setStyleSheet("QPushButton{background:#00e676;color:#0b0d1a;border:0;border-radius:14px;"
                             "padding:14px;font-size:16px;font-weight:bold;}");
        l->addWidget(apply);
        auto *close = new QPushButton(T8("Cancelar"));
        close->setStyleSheet(btnCss());
        QObject::connect(close, &QPushButton::clicked, d, &QDialog::reject);
        l->addWidget(close);

        QWidget *par = parentWidget();
        QObject::connect(apply, &QPushButton::clicked, d, [d, cv, par] {
            if (!toolsHooks().reverse) {
                showToast(par, T8("Motor de vídeo não conectado."));
            } else {
                toolsHooks().reverse((*cv)[0], (*cv)[1], (*cv)[2], (*cv)[3]);
                showToast(par, T8("Reverse aplicado"));
            }
            d->accept();
        });
        d->show();
    }

    // ---------- Twixtor Normal / Pro ----------
    void twixtorDialog(bool pro) {
        QDialog *d = newDialog(pro ? T8("Twixtor Pro") : T8("Twixtor Normal"));
        QVBoxLayout *l = layOf(d);
        l->addWidget(new QLabel(pro ? T8("Pro: interpolação de movimento de alta qualidade (render mais lento).")
                                    : T8("Normal: interpolação rápida.")));

        auto *label = new QLabel(T8("Velocidade: 50%"));
        auto *slider = new QSlider(Qt::Horizontal);
        slider->setRange(10, 100);
        slider->setValue(50);
        slider->setMinimumHeight(48);
        QObject::connect(slider, &QSlider::valueChanged, d, [label](int v) {
            label->setText(T8("Velocidade: ") + QString::number(v) + "%");
        });
        l->addWidget(label);
        l->addWidget(slider);

        auto *apply = new QPushButton(T8("Aplicar Twixtor"));
        apply->setStyleSheet("QPushButton{background:#00e676;color:#0b0d1a;border:0;border-radius:14px;"
                             "padding:14px;font-size:16px;font-weight:bold;}");
        l->addWidget(apply);
        auto *close = new QPushButton(T8("Cancelar"));
        close->setStyleSheet(btnCss());
        QObject::connect(close, &QPushButton::clicked, d, &QDialog::reject);
        l->addWidget(close);

        QWidget *par = parentWidget();
        QObject::connect(apply, &QPushButton::clicked, d, [d, slider, pro, par] {
            if (!toolsHooks().twixtor) {
                showToast(par, T8("Motor de vídeo não conectado."));
            } else {
                toolsHooks().twixtor(pro, slider->value());
                showToast(par, T8("Twixtor aplicado"));
            }
            d->accept();
        });
        d->show();
    }

    QPoint m_grab, m_pressParent;
    bool m_moved = false;
};
