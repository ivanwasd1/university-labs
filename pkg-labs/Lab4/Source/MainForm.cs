using System;
using System.ComponentModel;
using System.Drawing;
using System.Windows.Forms;

namespace RasterLab
{
    public class MainForm : Form
    {
        static readonly Color Navy = Color.FromArgb(28, 47, 66);
        static readonly Color Teal = Color.FromArgb(6, 111, 114);
        static readonly Color Muted = Color.FromArgb(73, 95, 113);
        static readonly Color Paper = Color.FromArgb(240, 244, 247);

        readonly GridPainter field = new GridPainter();
        readonly Chart chart = new Chart();
        readonly ComboBox algorithm = new ComboBox(), series = new ComboBox(), metric = new ComboBox();
        readonly NumericUpDown[] input = new NumericUpDown[4];
        readonly Label[] names = new Label[4];
        readonly Panel drawing = new Panel(), stats = new Panel();
        readonly int[] line = {-7, -3, 7, 3}, curve = {0, 0, 7, 4};
        Button showGrid, showStats, run;
        Label status, cell, zoomLabel, help, progress;
        bool loading, autoZoom = true;
        int mode = 2;

        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new MainForm());
        }

        static T Place<T>(Control parent, T c, int x, int y, int w, int h) where T : Control
        {
            c.SetBounds(x, y, w, h);
            parent.Controls.Add(c);
            return c;
        }

        static Label Caption(Control p, string text, int x, int y, int w, int h, bool bold = false)
        {
            var label = new Label {Text = text, ForeColor = bold ? Navy : Muted,
                TextAlign = ContentAlignment.MiddleLeft};
            if (bold) label.Font = new Font(p.Font, FontStyle.Bold);
            return Place(p, label, x, y, w, h);
        }

        static Button ButtonAt(Control p, string text, int x, int y, int w, EventHandler click)
        {
            var b = new Button { Text = text, FlatStyle = FlatStyle.Flat,
                ForeColor = Navy, BackColor = Color.White, Cursor = Cursors.Hand };
            b.FlatAppearance.BorderSize = 0;
            b.Click += click;
            return Place(p, b, x, y, w, 34);
        }

        public MainForm()
        {
            Text = "Базовые растровые алгоритмы";
            StartPosition = FormStartPosition.CenterScreen;
            Font = new Font("Segoe UI", 10);
            ForeColor = Navy;
            BackColor = Paper;
            MinimumSize = new Size(858, 592);
            var area = Screen.PrimaryScreen.WorkingArea;
            ClientSize = new Size(Math.Min(1090, area.Width-36), Math.Min(662, area.Height-64));

            Panel header = Place(this, new Panel {BackColor = Navy}, 0, 0, ClientSize.Width, 58);
            header.Anchor = AnchorStyles.Left | AnchorStyles.Top | AnchorStyles.Right;
            Label title = Caption(header, "Растровые алгоритмы", 20, 4, 350, 49, true);
            title.ForeColor = Color.White;
            title.Font = new Font(Font.FontFamily, 14, FontStyle.Bold);
            showGrid = ButtonAt(header, "Построение", header.Width-325, 12, 143, delegate {Switch(false);});
            showStats = ButtonAt(header, "Число шагов", header.Width-174, 12, 155, delegate {Switch(true);});
            showStats.Anchor = showGrid.Anchor = AnchorStyles.Right | AnchorStyles.Top;

            foreach (var panel in new[]{drawing, stats})
            {
                Place(this, panel, 0, 58, ClientSize.Width, ClientSize.Height-58);
                panel.Anchor = AnchorStyles.Left | AnchorStyles.Right | AnchorStyles.Top | AnchorStyles.Bottom;
            }
            SetupDrawing();
            SetupStats();
            Switch(false);
        }

        void Switch(bool showResults)
        {
            drawing.Visible = !showResults;
            stats.Visible = showResults;
            showGrid.BackColor = showResults ? Navy : Teal;
            showStats.BackColor = showResults ? Teal : Navy;
            showGrid.ForeColor = showStats.ForeColor = Color.White;
        }

        void SetupDrawing()
        {
            var p = Place(drawing, new Panel(), 18, 10, 238, 472);
            Caption(p, "Алгоритм", 0, 0, 232, 26, true);
            algorithm.DropDownStyle = ComboBoxStyle.DropDownList;
            algorithm.Items.AddRange(Benchmark.Names);
            Place(p, algorithm, 0, 33, 232, 30);
            for (int i = 0; i < input.Length; i++)
            {
                int x = i % 2 * 122, y = 76 + i / 2 * 70;
                names[i] = Caption(p, "", x, y, 110, 24);
                input[i] = Place(p, new NumericUpDown {Minimum=-96, Maximum=96}, x, y+26, 110, 28);
                input[i].ValueChanged += delegate { if (!loading) Redraw(); };
                input[i].Enter += (sender,e) => ((NumericUpDown)sender).Select(0, 10);
            }
            Caption(p, "Масштаб", 0, 224, 120, 25, true);
            zoomLabel = Caption(p, "", 118, 224, 114, 25);
            zoomLabel.TextAlign = ContentAlignment.MiddleRight;
            ButtonAt(p, "−", 0, 258, 46, delegate {Zoom(-1);});
            ButtonAt(p, "+", 53, 258, 46, delegate {Zoom(1);});
            ButtonAt(p, "Вписать", 106, 258, 126, delegate {autoZoom = true; Redraw();});
            Caption(p, "Управление", 0, 321, 224, 26, true);
            help = Caption(p, "", 0, 352, 225, 96);
            help.TextAlign = ContentAlignment.TopLeft;

            Place(drawing, field, 270, 16, drawing.Width-288, drawing.Height-65);
            field.Anchor = AnchorStyles.Left | AnchorStyles.Top | AnchorStyles.Right | AnchorStyles.Bottom;
            status = Caption(drawing, "", 270, drawing.Height-45, 320, 38, true);
            status.Anchor = AnchorStyles.Left | AnchorStyles.Bottom;
            cell = Caption(drawing, "", drawing.Width-244, drawing.Height-45, 226, 38);
            cell.Anchor = AnchorStyles.Right | AnchorStyles.Bottom;
            cell.TextAlign = ContentAlignment.MiddleRight;
            field.CellInfo = s => cell.Text = s;
            field.Selection = SelectPoints;
            field.Zoom = Zoom;
            field.SizeChanged += delegate { if (!loading) Redraw(); };
            algorithm.SelectedIndexChanged += delegate {
                mode = algorithm.SelectedIndex;
                bool isLine = mode < 5;
                string[] labels = isLine ? new[]{"X начала", "Y начала", "X конца", "Y конца"}
                    : new[]{"Центр X", "Центр Y", mode == 5 ? "Радиус" : "Полуось X", "Полуось Y"};
                loading = true;
                for (int i = 0; i < 4; i++)
                {
                    names[i].Text = labels[i];
                    names[i].Visible = input[i].Visible = mode != 5 || i != 3;
                    input[i].Minimum = !isLine && i >= 2 ? 0 : -96;
                    input[i].Value = (isLine ? line : curve)[i];
                }
                help.Text = (isLine ? "Протяните отрезок мышью." :
                    "Тяните от центра к краю.") +
                    "\nКолесо меняет масштаб.\n\nНаведите мышь на клетку, чтобы увидеть её вес α.";
                loading = false;
                Redraw();
            };
            algorithm.SelectedIndex = mode;
        }

        void SelectPoints(Point a, Point b)
        {
            int dx = Math.Abs(a.X-b.X), dy = Math.Abs(a.Y-b.Y);
            int[] data = {a.X, a.Y, b.X, b.Y};
            if (mode == 5) { data[2] = (int)Math.Round(Math.Sqrt(dx*dx+dy*dy)); data[3] = curve[3]; }
            if (mode == 6) { data[2] = dx; data[3] = dy; }
            loading = true;
            for (int i = 0; i < 4; i++)
                input[i].Value = Math.Max(input[i].Minimum, Math.Min(input[i].Maximum, data[i]));
            loading = false;
            Redraw();
        }

        void Zoom(int direction)
        {
            autoZoom = false;
            int s = field.ScalePx;
            field.ScalePx = Math.Max(1, Math.Min(96, s + direction * Math.Max(1, s/6)));
            Redraw();
        }

        void Redraw()
        {
            var a = mode < 5 ? line : curve;
            for (int i = 0; i < 4; i++) a[i] = (int)input[i].Value;
            int x = Math.Abs(a[0]), y = Math.Abs(a[1]);
            int rx = mode < 5 ? Math.Max(x, Math.Abs(a[2])) : x + a[2];
            int ry = mode < 5 ? Math.Max(y, Math.Abs(a[3])) : y + (mode == 5 ? a[2] : a[3]);
            if (autoZoom && !field.Capture)
                field.ScalePx = Math.Max(1, Math.Min(44, Math.Min((field.Width-70)/(2*rx+1),
                                                                  (field.Height-62)/(2*ry+1))));
            zoomLabel.Text = field.ScalePx + " пкс / клетка";
            field.Grid.Clear();
            int steps = Benchmark.Methods[mode](field.Grid, a[0], a[1], a[2], a[3]);
            field.Invalidate();
            status.Text = "Шагов: " + steps + "      Обращений к растру: " + field.Grid.Writes;
            cell.Text = "";
        }

        void SetupStats()
        {
            series.DropDownStyle = ComboBoxStyle.DropDownList;
            series.Items.AddRange(new[]{"Количество отрезков", "Длина отрезка", "Окружности и эллипсы"});
            Place(stats, series, 18, 21, 245, 32);
            series.SelectedIndexChanged += delegate { chart.Index = series.SelectedIndex; chart.Invalidate(); };
            series.SelectedIndex = 0;
            metric.DropDownStyle = ComboBoxStyle.DropDownList;
            metric.Items.AddRange(new[]{"Шаги построения", "Обращения к растру"});
            Place(stats, metric, 275, 21, 200, 32);
            metric.SelectedIndexChanged += delegate {
                chart.ShowWrites = metric.SelectedIndex == 1;
                chart.Invalidate();
            };
            metric.SelectedIndex = 0;
            progress = Caption(stats, "", 490, 16, 150, 34);
            run = ButtonAt(stats, "Посчитать", stats.Width-192, 16, 174, StartBenchmark);
            run.ForeColor = Color.White;
            run.BackColor = Teal;
            run.Anchor = AnchorStyles.Top | AnchorStyles.Right;
            Place(stats, chart, 18, 65, stats.Width-36, stats.Height-83);
            chart.Anchor = AnchorStyles.Left | AnchorStyles.Right | AnchorStyles.Top | AnchorStyles.Bottom;
        }

        void StartBenchmark(object sender, EventArgs e)
        {
            run.Enabled = false;
            progress.Text = "Подготовка…";
            var worker = new BackgroundWorker {WorkerReportsProgress=true};
            worker.DoWork += (s,args) => args.Result = Benchmark.Run(worker.ReportProgress);
            worker.ProgressChanged += (s,args) => progress.Text = "Подсчёт   " + args.ProgressPercentage + " %";
            worker.RunWorkerCompleted += (s,args) => {
                worker.Dispose();
                if (IsDisposed) return;
                if (args.Error != null) progress.Text = args.Error.Message;
                else
                {
                    chart.Data = (Benchmark.Series[])args.Result;
                    chart.Invalidate();
                    progress.Text = "Готово";
                }
                run.Enabled = true;
            };
            worker.RunWorkerAsync();
        }
    }
}
