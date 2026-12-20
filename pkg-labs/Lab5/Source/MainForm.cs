using System;
using System.Drawing;
using System.Windows.Forms;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.ComponentModel;

namespace Clipping
{
    public class MainForm : Form
    {
        [DllImport("winmm.dll")] static extern uint timeBeginPeriod(uint ms);
        [DllImport("winmm.dll")] static extern uint timeEndPeriod(uint ms);

        readonly Plot plot=new Plot();
        readonly ComboBox scenes=new ComboBox(), method=new ComboBox();
        readonly Button open=new Button(), reset=new Button(), fit=new Button();
        readonly Timer timer=new Timer {Interval=8};
        readonly Stopwatch watch=new Stopwatch();
        int previous,frames;
        string path;
        bool busy,changedResolution;

        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.Run(new MainForm());
        }

        public MainForm()
        {
            Text="Отсечение отрезков и многоугольников";
            Font=new Font("Segoe UI",15,GraphicsUnit.Pixel);
            AutoScaleMode=AutoScaleMode.None;
            StartPosition=FormStartPosition.CenterScreen;
            ClientSize=new Size(1040,610);
            MinimumSize=new Size(945,590);
            BackColor=Color.White;
            var bar=new Panel { Height=58, Dock=DockStyle.Top };
            plot.Dock=DockStyle.Fill;
            Controls.Add(plot);
            Controls.Add(bar);
            bar.Controls.Add(new Label {Text="Пример",Location=new Point(15,18),AutoSize=true});
            bar.Controls.Add(new Label {Text="Метод",Location=new Point(326,18),AutoSize=true});
            AddList(bar,scenes,86,225);
            AddList(bar,method,385,217);
            for(int i=0;i<8;i++) scenes.Items.Add(Examples.Names[i]);
            method.Items.AddRange(new[]{"Лианг–Барски","Сазерленд–Коэн"});

            AddButton(bar,open,617,"Файл…",Open);
            AddButton(bar,reset,718,"Сброс",delegate { SelectScene(); });
            AddButton(bar,fit,819,"Вписать",delegate { if(plot.Dynamic) Measurements(); else plot.Fit(); });
            method.SelectedIndex=0;
            method.SelectedIndexChanged+=delegate
            {
                plot.Liang=method.SelectedIndex!=1;
                plot.Invalidate();
            };
            scenes.SelectedIndexChanged+=delegate { SelectScene(); };
            plot.Pause=delegate { if(timer.Enabled) Animate(false); };
            timer.Tick+=delegate
            {
                double sec=watch.Elapsed.TotalSeconds;
                plot.Advance(sec);
                plot.Refresh();
                frames++;
                if(watch.ElapsedMilliseconds-previous>=1000)
                {
                    plot.Fps=frames*1000.0/(watch.ElapsedMilliseconds-previous);
                    previous=(int)watch.ElapsedMilliseconds;
                    frames=0;
                }
            };
            FormClosed+=delegate { Animate(false); timer.Dispose(); };
            scenes.SelectedIndex=0;
        }

        void AddList(Panel bar,ComboBox list,int x,int width)
        {
            list.DropDownStyle=ComboBoxStyle.DropDownList;
            list.SetBounds(x,15,width,30);
            bar.Controls.Add(list);
        }
        void AddButton(Panel bar,Button btn,int x,string text,EventHandler click)
        {
            btn.Text=text;
            btn.SetBounds(x,12,95,34);
            btn.UseVisualStyleBackColor=true;
            btn.Click+=click;
            bar.Controls.Add(btn);
        }

        void SelectScene()
        {
            int id=scenes.SelectedIndex;
            Examples data;
            try { data=id==8 ? Examples.Load(path) : new Examples(id); }
            catch(Exception e)
            {
                MessageBox.Show(this,e.Message,"Не удалось открыть файл");
                scenes.SelectedIndex=0;
                return;
            }
            Animate(false);
            plot.LoadScene(data,id==7);
            if(data.Rings.Count>0)
            {
                if(method.Items.Count==2) method.Items.Add("Уайлер–Атертон");
                method.SelectedIndex=2;
                method.Enabled=false;
            }
            else
            {
                method.Enabled=true;
                if(method.Items.Count==3) { method.SelectedIndex=0; method.Items.RemoveAt(2); }
            }
            fit.Text=plot.Dynamic ? "Замеры" : "Вписать";
            fit.Enabled=!plot.Dynamic || !busy;
            Animate(plot.Dynamic);
        }

        void Open(object sender,EventArgs args)
        {
            if(plot.Dynamic) { Animate(!timer.Enabled); return; }
            using(var dialog=new OpenFileDialog())
            {
                dialog.InitialDirectory=Application.StartupPath;
                dialog.Filter="Отрезки (*.txt)|*.txt|Все файлы (*.*)|*.*";
                if(dialog.ShowDialog(this)!=DialogResult.OK) return;
                path=dialog.FileName;
                if(scenes.Items.Count==8) scenes.Items.Add(Examples.Names[8]);
                if(scenes.SelectedIndex==8) SelectScene(); else scenes.SelectedIndex=8;
            }
        }

        void Animate(bool play)
        {
            if(changedResolution) { timeEndPeriod(1); changedResolution=false; }
            if(play)
            {
                changedResolution=timeBeginPeriod(1)==0;
                plot.StartMotion();
                plot.Fps=0;
                frames=previous=0;
                watch.Restart();
            }
            else watch.Stop();
            timer.Enabled=play;
            plot.Playing=play;
            open.Text=plot.Dynamic ? (play?"Пауза":"Пуск") : "Файл…";
            plot.Invalidate();
        }

        void Measurements()
        {
            Animate(false);
            busy=true;
            fit.Enabled=false;
            fit.Text="Замер…";
            var work=new BackgroundWorker();
            QuadTree tree=plot.Tree;
            work.DoWork+=delegate(object sender,DoWorkEventArgs args) { args.Result=Benchmark.Run(tree); };
            work.RunWorkerCompleted+=delegate(object sender,RunWorkerCompletedEventArgs args)
            {
                if(IsDisposed) return;
                busy=false;
                fit.Enabled=true;
                fit.Text=plot.Dynamic ? "Замеры" : "Вписать";
                if(args.Error!=null) { MessageBox.Show(this,args.Error.Message); return; }
                using(var form=new Form())
                {
                    form.Text="Лианг–Барски   •   Средние значения на одно положение окна";
                    form.StartPosition=FormStartPosition.CenterParent;
                    form.Font=Font;
                    form.ClientSize=new Size(852,405);
                    var list=new ListView { Dock=DockStyle.Fill,View=View.Details,GridLines=true,FullRowSelect=true };
                    string[] names={"Отрезков","Глубина","Проверено","Видно","Шаги","Умнож.","Деления","Время, мс"};
                    foreach(string name in names) list.Columns.Add(name,104);
                    foreach(Benchmark.Row row in (System.Collections.Generic.List<Benchmark.Row>)args.Result)
                        list.Items.Add(new ListViewItem(new[]{row.Size.ToString(),row.Depth.ToString(),
                            row.Checked.ToString(),row.Visible.ToString(),row.Steps.ToString(),row.Mul.ToString(),
                            row.Div.ToString(),row.Milliseconds.ToString("F4")}));
                    var note=new Label { Dock=DockStyle.Bottom,Height=84,Padding=new Padding(12,6,12,4),
                        Text="Поле 10 000 × 10 000, окно 240 × 170. При глубине 0 перебираются все отрезки.\n"+
                             "Проверено — число отрезков до фильтра AABB. Шаг — проверка одной границы после фильтра.\n"+
                             "Время — медиана пяти серий по 24 положения окна, без построения дерева и рисования." };
                    form.Controls.Add(list);
                    form.Controls.Add(note);
                    form.ShowDialog(this);
                }
            };
            work.RunWorkerAsync();
        }
    }
}
