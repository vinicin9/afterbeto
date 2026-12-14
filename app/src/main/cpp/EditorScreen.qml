import QtQuick
import QtQuick.Controls
import QtQuick.Layouts

Page {
    id: root
    property string projectId: ""
    property string projectName: "Novo projeto"
    property string resolution: "1080x1920"
    property color bgColor: "#000000"
    signal closeRequested()

    readonly property real aspect: {
        var p = resolution.split("x")
        return p.length === 2 ? Number(p[0]) / Number(p[1]) : 9 / 16
    }

    background: Rectangle { color: "#0b0d1a" }

    ColumnLayout {
        anchors.fill: parent
        spacing: 0

        // Barra superior
        Rectangle {
            Layout.fillWidth: true
            Layout.preferredHeight: 52
            color: "#121629"
            RowLayout {
                anchors.fill: parent
                anchors.margins: 8
                ToolButton { text: "←"; font.pixelSize: 22; onClicked: root.closeRequested() }
                Label { text: root.projectName; color: "white"; font.bold: true; Layout.fillWidth: true }
            }
        }

        // Preview do vídeo
        Rectangle {
            Layout.fillWidth: true
            Layout.preferredHeight: root.height * 0.5
            color: "#1a1a1a"
            Rectangle {
                anchors.centerIn: parent
                height: Math.min(parent.height - 16, (parent.width - 16) / root.aspect)
                width: height * root.aspect
                color: root.bgColor
                border.color: "#666"
            }
        }

        // Controles
        Rectangle {
            Layout.fillWidth: true
            Layout.preferredHeight: 52
            color: "#0f1222"
            RowLayout {
                anchors.fill: parent
                Repeater {
                    model: ["↶", "↷", "⏮", "▶", "⏭", "⊕", "⛶"]
                    delegate: ToolButton {
                        text: modelData
                        enabled: index > 1
                        font.pixelSize: 20
                        Layout.fillWidth: true
                    }
                }
            }
        }

        // Timeline
        Rectangle {
            Layout.fillWidth: true
            Layout.fillHeight: true
            color: "#0b0d1a"
            Rectangle { width: parent.width; height: 22; color: "#0f1222"
                Label { anchors.centerIn: parent; text: "00:00:00"; color: "white"; font.pixelSize: 11 } }
            Rectangle { x: parent.width / 2 - 1; y: 22; width: 2; height: parent.height - 22; color: "#ff3b30" }
        }

        // Ferramentas
        Rectangle {
            Layout.fillWidth: true
            Layout.preferredHeight: 72
            color: "#0f1222"
            ListView {
                anchors.fill: parent
                orientation: ListView.Horizontal
                clip: true
                model: ["Adicionar", "IA", "Biblioteca", "Upscale", "Legendas", "Link",
                        "Scripts do AE", "Remover BG", "Separar partes", "Colorizar", "Profundidade"]
                delegate: ItemDelegate {
                    width: 88
                    height: ListView.view.height
                    contentItem: Label {
                        text: modelData
                        color: index === 0 ? "#00e676" : "#9aa3c0"
                        font.pixelSize: 11
                        horizontalAlignment: Text.AlignHCenter
                        verticalAlignment: Text.AlignVCenter
                        wrapMode: Text.WordWrap
                    }
                    background: Item {}
                }
            }
        }
    }
}
