#include "projectmanager.h"
#include <QDateTime>
#include <QDir>
#include <QFile>
#include <QJsonDocument>
#include <QJsonObject>
#include <QStandardPaths>
#include <QUuid>

ProjectManager::ProjectManager(QObject *parent) : QObject(parent) { load(); }

QString ProjectManager::filePath() const {
    const QString dir = QStandardPaths::writableLocation(QStandardPaths::AppDataLocation);
    QDir().mkpath(dir);
    return dir + "/projects.json";
}

void ProjectManager::load() {
    QFile f(filePath());
    if (!f.open(QIODevice::ReadOnly)) return;
    const QJsonDocument doc = QJsonDocument::fromJson(f.readAll());
    if (doc.isArray()) m_projects = doc.array();
}

void ProjectManager::save() const {
    QFile f(filePath());
    if (!f.open(QIODevice::WriteOnly | QIODevice::Truncate)) return;
    f.write(QJsonDocument(m_projects).toJson());
}

QVariantList ProjectManager::projects() const { return m_projects.toVariantList(); }

QVariantMap ProjectManager::createProject(const QString &name, const QString &resolution,
                                          int fps, const QString &background) {
    QString finalName = name.trimmed();
    if (finalName.isEmpty())
        finalName = QString("Novo projeto %1").arg(m_projects.size() + 1);

    QJsonObject p;
    p["id"] = QUuid::createUuid().toString(QUuid::WithoutBraces);
    p["name"] = finalName;
    p["resolution"] = resolution;
    p["fps"] = fps;
    p["background"] = background;
    p["createdAt"] = QDateTime::currentSecsSinceEpoch();
    p["clips"] = QJsonArray();

    m_projects.append(p);
    save();
    emit projectsChanged();
    emit projectCreated(p["id"].toString());
    return p.toVariantMap();
}

QVariantMap ProjectManager::getProject(const QString &id) const {
    for (const auto &v : m_projects)
        if (v.toObject()["id"].toString() == id) return v.toObject().toVariantMap();
    return {};
}
