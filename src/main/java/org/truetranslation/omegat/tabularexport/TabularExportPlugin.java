package org.truetranslation.omegat.tabularexport;

import org.omegat.core.Core;
import org.omegat.core.CoreEvents;
import org.omegat.core.events.IApplicationEventListener;
import org.truetranslation.omegat.tabularexport.gui.TabularExportDialog;

import javax.swing.*;
import java.awt.*;

public class TabularExportPlugin {
    public static void loadPlugins() {
        CoreEvents.registerApplicationEventListener(new IApplicationEventListener() {
            @Override
            public void onApplicationStartup() {
                JMenuItem item = new JMenuItem(Messages.plain("menu.export"));
                item.setEnabled(Core.getProject() != null && Core.getProject().isProjectLoaded());
                CoreEvents.registerProjectChangeListener(eventType ->
                    SwingUtilities.invokeLater(() ->
                        item.setEnabled(Core.getProject() != null && Core.getProject().isProjectLoaded())
                    )
                );
                item.addActionListener(e -> {
                    if (!Core.getProject().isProjectLoaded()) {
                        JOptionPane.showMessageDialog(
                            Core.getMainWindow().getApplicationFrame(),
                            Messages.plain("msg.noProject"),
                            Messages.plain("dialog.title"),
                            JOptionPane.INFORMATION_MESSAGE
                        );
                        return;
                    }
                    TabularExportDialog dialog = new TabularExportDialog(Core.getMainWindow().getApplicationFrame());
                    dialog.setVisible(true);
                });

                JMenu projectMenu = Core.getMainWindow().getMainMenu().getProjectMenu();
                int insertIndex = findProjectPropertiesIndex(projectMenu);
                if (insertIndex >= 0) {
                    if (insertIndex > 0 && !(projectMenu.getMenuComponent(insertIndex - 1) instanceof JSeparator)) {
                        projectMenu.insertSeparator(insertIndex++);
                    }
                    projectMenu.insert(item, insertIndex++);
                    if (insertIndex < projectMenu.getMenuComponentCount()
                        && !(projectMenu.getMenuComponent(insertIndex) instanceof JSeparator)) {
                        projectMenu.insertSeparator(insertIndex);
                    }
                } else {
                    if (projectMenu.getMenuComponentCount() > 0
                        && !(projectMenu.getMenuComponent(projectMenu.getMenuComponentCount() - 1) instanceof JSeparator)) {
                        projectMenu.addSeparator();
                    }
                    projectMenu.add(item);
                }
            }

            @Override
            public void onApplicationShutdown() {
            }
        });
    }

    private static int findProjectPropertiesIndex(JMenu projectMenu) {
        for (int i = 0; i < projectMenu.getMenuComponentCount(); i++) {
            Component comp = projectMenu.getMenuComponent(i);
            if (comp instanceof JMenuItem) {
                String actionCmd = ((JMenuItem) comp).getActionCommand();
                String name = comp.getName();
                if ("projectEditMenuItem".equals(actionCmd) || "projectEditMenuItem".equals(name)) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static void unloadPlugins() {
    }
}
