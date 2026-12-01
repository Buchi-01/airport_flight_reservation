package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class LoginFrame extends JFrame {
    public LoginFrame(Client client) {
        super("Airport Reservation System - Sign In (" + client.getEndpoint() + ")");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(UiUtil.BG_CANVAS);
        setLayout(new BorderLayout());

        add(UiUtil.headerBanner("Airport Flight Reservation",
                "Real-time flight schedules, seat maps & instant booking"), BorderLayout.NORTH);

        JTextField idField = new JTextField(22);
        JPasswordField pwField = new JPasswordField(22);
        UiUtil.styleField(idField);
        UiUtil.styleField(pwField);

        JButton loginBtn = UiUtil.primaryButton("Sign In");
        JButton registerBtn = UiUtil.secondaryButton("Create Passenger Account");

        JPanel form = UiUtil.cardPanel(new GridBagLayout(), 22, 24);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JLabel welcome = new JLabel("Welcome back");
        welcome.setFont(UiUtil.FONT_SECTION);
        welcome.setForeground(UiUtil.TEXT_PRIMARY);
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 14, 0);
        form.add(welcome, gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 12, 0);
        form.add(UiUtil.labeledField("Email or Admin Username", idField), gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 18, 0);
        form.add(UiUtil.labeledField("Password", pwField), gbc);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(registerBtn);
        buttons.add(loginBtn);
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 12, 0);
        form.add(buttons, gbc);

        JLabel hint = new JLabel("Passengers can register with email; staff use admin credentials.",
                SwingConstants.CENTER);
        hint.setFont(UiUtil.FONT_SMALL);
        hint.setForeground(UiUtil.TEXT_MUTED);
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 0, 0);
        form.add(hint, gbc);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UiUtil.BG_CANVAS);
        wrapper.setBorder(new EmptyBorder(18, 22, 22, 22));
        wrapper.add(form, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);

        getRootPane().setDefaultButton(loginBtn);

        loginBtn.addActionListener(e -> {
            Message r = UiUtil.call(this, client, new Message(Protocol.LOGIN,
                    idField.getText().trim(), new String(pwField.getPassword())));
            if (r != null && r.isOk()) {
                new Dashboard(client, r.arg(0), r.arg(1)).setVisible(true);
                dispose();
            }
        });
        registerBtn.addActionListener(e -> new RegisterFrame(client).setVisible(true));

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }
}
