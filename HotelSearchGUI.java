package Project1;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;

/**
 * Main Swing GUI for the Hotel Price Scraper.
 *
 * Panels:
 *  ┌─────────────────────────────────────────────────────┐
 *  │  🏨 Hotel Price Comparator                          │
 *  ├──────────────┬──────────────┬───────────────────────┤
 *  │ Hotels       │ Cities       │ Dates & OTA Options   │
 *  ├──────────────┴──────────────┴───────────────────────┤
 *  │  [RUN]  Progress bar                                │
 *  ├─────────────────────────────────────────────────────┤
 *  │  Log output (scrollable)                            │
 *  ├─────────────────────────────────────────────────────┤
 *  │  Results table (lowest prices)                      │
 *  └─────────────────────────────────────────────────────┘
 */
public class HotelSearchGUI extends JFrame {

    // ── Input panels ──────────────────────────────────────
    private final DefaultListModel<String> hotelListModel = new DefaultListModel<>();
    private final DefaultListModel<String> cityListModel  = new DefaultListModel<>();
    private final JList<String> hotelJList  = new JList<>(hotelListModel);
    private final JList<String> cityJList   = new JList<>(cityListModel);
    private final JTextField hotelInput     = new JTextField(15);
    private final JTextField cityInput      = new JTextField(15);

    // ── Date fields ────────────────────────────────────────
    private final JTextField startDateField = new JTextField("2025-11-15", 12);
    private final JTextField endDateField   = new JTextField("2026-05-31", 12);

    // ── OTA checkboxes ─────────────────────────────────────
    private final Map<String, JCheckBox> otaCheckboxes = new LinkedHashMap<>();

    // ── API key ────────────────────────────────────────────
    private final JTextField apiKeyField = new JTextField(28);

    // ── Run controls ───────────────────────────────────────
    private final JButton runButton     = new JButton("▶  Run Scraper");
    private final JButton clearButton   = new JButton("Clear DB");
    private final JButton showResults   = new JButton("Show Results");
    private final JProgressBar progressBar = new JProgressBar(0, 100);

    // ── Log ────────────────────────────────────────────────
    private final JTextArea logArea = new JTextArea(10, 60);

    // ── Results table ──────────────────────────────────────
    private final DefaultTableModel tableModel = new DefaultTableModel();
    private final JTable resultsTable = new JTable(tableModel);

    // ── Back-end ───────────────────────────────────────────
    private HotelAutomation automation;
    private DatabaseManager  dbManager;

    // ─────────────────────────────────────────────────────
    public HotelSearchGUI() {
        super("🏨 Hotel Price Comparator");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 820);
        setMinimumSize(new Dimension(900, 700));
        setLocationRelativeTo(null);

        initBackend();
        buildUI();
        populateDefaults();
        setVisible(true);
    }

    private void initBackend() {
        dbManager  = new DatabaseManager();
        XoteloApiService apiService = new XoteloApiService();
        automation = new HotelAutomation(dbManager, apiService);

        automation.setLogCallback(msg -> SwingUtilities.invokeLater(() -> {
            logArea.append(msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        }));

        automation.setProgressCallback((done, total) -> SwingUtilities.invokeLater(() -> {
            int pct = (int) ((done / (double) total) * 100);
            progressBar.setValue(pct);
            progressBar.setString(done + " / " + total + "  (" + pct + "%)");
        }));

        automation.setDoneCallback(() -> SwingUtilities.invokeLater(() -> {
            runButton.setEnabled(true);
            progressBar.setValue(100);
            progressBar.setString("Complete!");
            JOptionPane.showMessageDialog(this,
                "✅ Scraping complete!\nData saved to hotel_prices.db",
                "Done", JOptionPane.INFORMATION_MESSAGE);
            refreshResultsTable();
        }));
    }

    // ─────────────────────────────────────────────────────
    private void buildUI() {
        setLayout(new BorderLayout(8, 8));
        ((JPanel) getContentPane()).setBorder(new EmptyBorder(10, 10, 10, 10));

        // Top: input area
        add(buildInputPanel(), BorderLayout.NORTH);

        // Center: log + results
        JSplitPane centerSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
            buildLogPanel(), buildResultsPanel());
        centerSplit.setResizeWeight(0.4);
        add(centerSplit, BorderLayout.CENTER);

        // Bottom: run controls
        add(buildRunPanel(), BorderLayout.SOUTH);
    }

    // ── Top input panel ───────────────────────────────────
    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 8, 0));

        panel.add(buildListPanel("Hotels", hotelListModel, hotelJList, hotelInput));
        panel.add(buildListPanel("Cities", cityListModel, cityJList, cityInput));
        panel.add(buildOptionsPanel());

        return panel;
    }

    private JPanel buildListPanel(String title,
                                   DefaultListModel<String> model,
                                   JList<String> list,
                                   JTextField inputField) {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(titledBorder(title));

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFont(new Font("SansSerif", Font.PLAIN, 12));
        panel.add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(4, 0));
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 12));
        bottom.add(inputField, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 2, 0));
        JButton addBtn = smallButton("➕ Add");
        JButton delBtn = smallButton("➖ Remove");

        addBtn.addActionListener(e -> {
            String val = inputField.getText().trim();
            if (!val.isEmpty() && !model.contains(val)) {
                model.addElement(val);
                inputField.setText("");
            }
        });
        inputField.addActionListener(e -> addBtn.doClick());

        delBtn.addActionListener(e -> {
            int idx = list.getSelectedIndex();
            if (idx >= 0) model.remove(idx);
        });

        buttons.add(addBtn);
        buttons.add(delBtn);
        bottom.add(buttons, BorderLayout.EAST);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel buildOptionsPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(titledBorder("Options"));

        // Date range
        JPanel datePanel = new JPanel(new GridLayout(4, 2, 4, 4));
        datePanel.setBorder(new TitledBorder("Date Range (YYYY-MM-DD)"));
        datePanel.add(new JLabel("Start Date:"));
        datePanel.add(startDateField);
        datePanel.add(new JLabel("End Date:"));
        datePanel.add(endDateField);
        panel.add(datePanel);
        panel.add(Box.createVerticalStrut(8));

        // OTA checkboxes
        JPanel otaPanel = new JPanel();
        otaPanel.setLayout(new BoxLayout(otaPanel, BoxLayout.Y_AXIS));
        otaPanel.setBorder(new TitledBorder("Compare Prices From"));

        List<String> otas = XoteloApiService.getAllKnownOtaNames();
        for (String ota : otas) {
            JCheckBox cb = new JCheckBox(ota, true);
            cb.setFont(new Font("SansSerif", Font.PLAIN, 12));
            otaCheckboxes.put(ota, cb);
            otaPanel.add(cb);
        }
        panel.add(otaPanel);
        panel.add(Box.createVerticalStrut(8));

        // RapidAPI key
        JPanel keyPanel = new JPanel(new BorderLayout(4, 0));
        keyPanel.setBorder(new TitledBorder("RapidAPI Key (for hotel search)"));
        apiKeyField.setFont(new Font("Monospaced", Font.PLAIN, 11));
        apiKeyField.setToolTipText("Get a free key at rapidapi.com — search for 'Xotelo Hotel Prices'");
        if (RapidApiConfig.isKeySet()) {
            apiKeyField.setText(RapidApiConfig.getKey());
        } else {
            apiKeyField.setText("");
            apiKeyField.putClientProperty("JTextField.placeholderText", "Paste your RapidAPI key here");
        }
        apiKeyField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                String k = apiKeyField.getText().trim();
                if (!k.isEmpty()) RapidApiConfig.setKey(k);
            }
        });
        JButton helpBtn = smallButton("?");
        helpBtn.addActionListener(e -> showApiKeyHelp());
        keyPanel.add(apiKeyField, BorderLayout.CENTER);
        keyPanel.add(helpBtn, BorderLayout.EAST);
        panel.add(keyPanel);

        return panel;
    }

    // ── Run panel (bottom bar) ────────────────────────────
    private JPanel buildRunPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 0));
        panel.setBorder(new EmptyBorder(6, 0, 0, 0));

        progressBar.setStringPainted(true);
        progressBar.setString("Ready");
        progressBar.setPreferredSize(new Dimension(0, 26));

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));

        runButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        runButton.setBackground(new Color(34, 139, 34));
        runButton.setForeground(Color.WHITE);
        runButton.setOpaque(true);
        runButton.addActionListener(e -> handleRun());

        clearButton.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this,
                "Clear ALL data from the database?", "Confirm", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                dbManager.clearAllData();
                tableModel.setRowCount(0);
                log("🗑 Database cleared.");
            }
        });

        showResults.addActionListener(e -> refreshResultsTable());

        btnPanel.add(runButton);
        btnPanel.add(clearButton);
        btnPanel.add(showResults);

        panel.add(btnPanel, BorderLayout.WEST);
        panel.add(progressBar, BorderLayout.CENTER);

        return panel;
    }

    // ── Log panel ─────────────────────────────────────────
    private JPanel buildLogPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(titledBorder("Log"));
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        logArea.setBackground(new Color(20, 20, 20));
        logArea.setForeground(new Color(180, 255, 180));
        panel.add(new JScrollPane(logArea), BorderLayout.CENTER);

        JButton clearLog = smallButton("Clear Log");
        clearLog.addActionListener(e -> logArea.setText(""));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
        top.add(clearLog);
        panel.add(top, BorderLayout.NORTH);

        return panel;
    }

    // ── Results table ─────────────────────────────────────
    private JPanel buildResultsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(titledBorder("Results — Top 10 Lowest Prices per Hotel / City / OTA"));

        resultsTable.setAutoCreateRowSorter(true);
        resultsTable.setFont(new Font("SansSerif", Font.PLAIN, 12));
        resultsTable.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        resultsTable.setRowHeight(22);
        resultsTable.setFillsViewportHeight(true);

        // Stripe rows
        resultsTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                if (!sel) setBackground(row % 2 == 0 ? Color.WHITE : new Color(240, 245, 255));
                return this;
            }
        });

        panel.add(new JScrollPane(resultsTable), BorderLayout.CENTER);
        return panel;
    }

    // ── Logic ─────────────────────────────────────────────
    private void handleRun() {
        // Validate API key
        String key = apiKeyField.getText().trim();
        if (!key.isEmpty()) RapidApiConfig.setKey(key);
        if (!RapidApiConfig.isKeySet()) {
            showApiKeyHelp();
            return;
        }

        // Collect hotels
        List<String> hotels = Collections.list(hotelListModel.elements());
        if (hotels.isEmpty()) {
            warn("Please add at least one hotel.");
            return;
        }

        // Collect cities
        List<String> cities = Collections.list(cityListModel.elements());
        if (cities.isEmpty()) {
            warn("Please add at least one city.");
            return;
        }

        // Parse dates
        LocalDate startDate, endDate;
        try {
            startDate = LocalDate.parse(startDateField.getText().trim());
            endDate   = LocalDate.parse(endDateField.getText().trim());
        } catch (DateTimeParseException ex) {
            warn("Invalid date format. Use YYYY-MM-DD (e.g. 2025-11-15).");
            return;
        }
        if (!startDate.isBefore(endDate)) {
            warn("Start date must be before end date.");
            return;
        }

        // Collect selected OTAs
        Set<String> selectedOtas = new LinkedHashSet<>();
        for (Map.Entry<String, JCheckBox> entry : otaCheckboxes.entrySet()) {
            if (entry.getValue().isSelected()) selectedOtas.add(entry.getKey());
        }
        if (selectedOtas.isEmpty()) {
            warn("Please select at least one booking site to compare.");
            return;
        }

        // Kick off
        runButton.setEnabled(false);
        progressBar.setValue(0);
        progressBar.setString("Starting...");
        logArea.setText("");

        automation.scrapeAndStore(hotels, cities, startDate, endDate, selectedOtas);
    }

    private void refreshResultsTable() {
        List<HotelData> all = automation.getAllData();

        // Collect all distinct OTA names in data
        Set<String> sources = new LinkedHashSet<>();
        for (HotelData d : all) if (d.getSource() != null) sources.add(d.getSource());

        // Build columns: Hotel | City | Date | <OTA1> | <OTA2> ...
        List<String> cols = new ArrayList<>(Arrays.asList("Hotel", "City", "Check-In Date"));
        cols.addAll(sources);

        tableModel.setColumnCount(0);
        tableModel.setRowCount(0);
        for (String col : cols) tableModel.addColumn(col);

        // Group by hotel+city+date
        Map<String, Map<String, Double>> grouped = new LinkedHashMap<>();
        for (HotelData d : all) {
            String rowKey = d.getHotelName() + "|" + d.getCity() + "|" + d.getCheckInDate();
            grouped.computeIfAbsent(rowKey, k -> new LinkedHashMap<>())
                   .put(d.getSource(), d.getPrice());
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy");

        for (Map.Entry<String, Map<String, Double>> entry : grouped.entrySet()) {
            String[] parts = entry.getKey().split("\\|");
            Object[] row = new Object[cols.size()];
            row[0] = parts[0];
            row[1] = parts[1];
            try {
                row[2] = LocalDate.parse(parts[2]).format(fmt);
            } catch (Exception ex) {
                row[2] = parts[2];
            }
            Map<String, Double> prices = entry.getValue();
            int i = 3;
            for (String src : sources) {
                Double p = prices.get(src);
                row[i++] = p != null ? String.format("$%.2f", p) : "—";
            }
            tableModel.addRow(row);
        }

        log("📊 Results table refreshed — " + grouped.size() + " rows.");
    }

    private void populateDefaults() {
        // Pre-fill hotel and city lists with project defaults
        for (String h : Arrays.asList("Holiday Inn", "Four Seasons", "Hyatt", "Hampton Inn", "Westgate")) {
            hotelListModel.addElement(h);
        }
        for (String c : Arrays.asList("Los Angeles", "Las Vegas", "Austin", "San Francisco", "New York")) {
            cityListModel.addElement(c);
        }
    }

    private void showApiKeyHelp() {
        JOptionPane.showMessageDialog(this,
            "<html><b>How to get your FREE RapidAPI key:</b><br><br>" +
            "1. Go to <u>https://rapidapi.com/signup</u> (free account)<br>" +
            "2. Search for <b>\"Xotelo Hotel Prices\"</b><br>" +
            "3. Click <b>Subscribe to Test</b> → choose the <b>FREE</b> plan<br>" +
            "4. Copy the key from the <b>Header Parameters</b> section<br>" +
            "5. Paste it into the API Key field in the app<br><br>" +
            "<i>Note: The /rates price endpoint works without a key.<br>" +
            "The key is only needed to search for hotel IDs.</i></html>",
            "How to get a RapidAPI Key", JOptionPane.INFORMATION_MESSAGE);
    }

    private void log(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void warn(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Input Error", JOptionPane.WARNING_MESSAGE);
    }

    private static TitledBorder titledBorder(String title) {
        return BorderFactory.createTitledBorder(
            BorderFactory.createEtchedBorder(), title,
            TitledBorder.LEFT, TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 12));
    }

    private static JButton smallButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("SansSerif", Font.PLAIN, 11));
        btn.setMargin(new Insets(2, 6, 2, 6));
        return btn;
    }
}
