package client;

import common.Message;
import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class RegisterFrame extends JFrame {
    public RegisterFrame(Client client) {
        super("Passenger Registration");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(UiUtil.BG_CANVAS);
        setLayout(new BorderLayout());

        add(UiUtil.headerBanner("Create Passenger Account",
                "Register once to search flights, pick seats, and receive live alerts"), BorderLayout.NORTH);

        JTextField name = new JTextField(22);
        JTextField email = new JTextField(22);
        JPasswordField pw = new JPasswordField(22);
        JPasswordField pw2 = new JPasswordField(22);
        UiUtil.styleField(name);
        UiUtil.styleField(email);
        UiUtil.styleField(pw);
        UiUtil.styleField(pw2);

        JButton submit = UiUtil.primaryButton("Create Account");
        JButton cancel = UiUtil.secondaryButton("Cancel");

        JPanel form = UiUtil.cardPanel(new GridBagLayout(), 20, 24);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 12, 0);
        form.add(UiUtil.labeledField("Full Name", name), gbc);

        gbc.gridy = 1;
        form.add(UiUtil.labeledField("Email Address", email), gbc);

        gbc.gridy = 2;
        form.add(UiUtil.labeledField("Password (6+ characters)", pw), gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 18, 0);
        form.add(UiUtil.labeledField("Confirm Password", pw2), gbc);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(submit);
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 0, 0);
        form.add(buttons, gbc);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UiUtil.BG_CANVAS);
        wrapper.setBorder(new EmptyBorder(18, 22, 22, 22));
        wrapper.add(form, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);

        getRootPane().setDefaultButton(submit);
        cancel.addActionListener(e -> dispose());

        submit.addActionListener(e -> {
            String p1 = new String(pw.getPassword());
            if (!p1.equals(new String(pw2.getPassword()))) {
                UiUtil.info(this, "Passwords do not match");
                return;
            }
            Message r = UiUtil.call(this, client,
                    new Message(Protocol.REGISTER, name.getText().trim(), email.getText().trim(), p1));
            if (r != null && r.isOk()) {
                UiUtil.info(this, r.arg(0));
                dispose();
            }
        });

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }
}
