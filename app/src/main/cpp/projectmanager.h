#pragma once
#include <QObject>
#include <QJsonArray>
#include <QVariantList>
#include <QVariantMap>

class ProjectManager : public QObject {
    Q_OBJECT
    Q_PROPERTY(QVariantList projects READ projects NOTIFY projectsChanged)
public:
    explicit ProjectManager(QObject *parent = nullptr);

    QVariantList projects() const;

    // Chamado pelo QML ao tocar em "CRIAR PROJETO"
    Q_INVOKABLE QVariantMap createProject(const QString &name,
                                          const QString &resolution = "1080x1920",
                                          int fps = 30,
                                          const QString &background = "#000000");
    Q_INVOKABLE QVariantMap getProject(const QString &id) const;

signals:
    void projectsChanged();
    void projectCreated(const QString &id);

private:
    QString filePath() const;
    void load();
    void save() const;

    QJsonArray m_projects;
};
