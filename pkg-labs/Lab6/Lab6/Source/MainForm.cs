using System;
using System.Drawing;
using System.Windows.Forms;

namespace Lab6
{
    public class MainForm : Form
    {
        readonly View[] views={new View(0),new View(1),new View(2),new View(3)};
        readonly ComboBox choice=new ComboBox();
        readonly CheckBox wire=new CheckBox(),axis=new CheckBox();
        readonly Panel top=new Panel(), tools=new Panel(), info=new Panel();
        readonly Label details=new Label(),stats=new Label(),error=new Label();
        readonly Label[,] matrix=new Label[4,4];
        readonly Font bold=new Font("Segoe UI",14,FontStyle.Bold,GraphicsUnit.Pixel);
        readonly Font numbers=new Font("Consolas",14,GraphicsUnit.Pixel);
        NumericUpDown seed,layers,angle;
        NumericUpDown[] move,scale,angles,p1,p2,light;
        Button generate;
        Scene scene;
        int currentSeed=17;

        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.Run(new MainForm());
        }

        public MainForm()
        {
            Text="Лабораторная работа 6. Трёхмерные объекты";
            AutoScaleMode=AutoScaleMode.None;
            Font=new Font("Segoe UI",14,GraphicsUnit.Pixel);
            ForeColor=Color.FromArgb(28,50,70);
            BackColor=Color.FromArgb(234,239,244);
            StartPosition=FormStartPosition.CenterScreen;
            ClientSize=new Size(1160,682);
            MinimumSize=new Size(1010,692);
            top.BackColor=tools.BackColor=info.BackColor=Color.White;
            Controls.AddRange(new Control[]{top,tools,info});
            Controls.AddRange(views);
            Toolbar();
            Operations();
            Place(info,details,15,6,970,22);
            Place(info,stats,15,31,1060,24);
            stats.Font=bold;
            Resize+=delegate { Arrange(); };
            Arrange();
            choice.SelectedIndex=0;
        }

        static void Place(Control parent,Control c,int x,int y,int w,int h)
        {
            c.SetBounds(x,y,w,h);
            parent.Controls.Add(c);
        }
        void Caption(Control parent,string text,int x,int y,int width,bool strong=false)
        {
            var label=new Label {Text=text};
            if(strong) label.Font=bold;
            Place(parent,label,x,y,width,23);
        }
        Button ActionButton(Control parent,string text,int x,int y,int w,Action click)
        {
            var b=new Button {Text=text,UseVisualStyleBackColor=true};
            Place(parent,b,x,y,w,31);
            b.Click+=delegate { click(); };
            return b;
        }
        NumericUpDown Number(Control parent,int x,int y,int width,decimal value,
                             decimal min,decimal max,int decimals)
        {
            var n=new NumericUpDown {Minimum=min,Maximum=max,DecimalPlaces=decimals,
                Value=value,Increment=decimals==2 ? 0.1m : 1m,TextAlign=HorizontalAlignment.Right};
            Place(parent,n,x,y,width,26);
            return n;
        }
        NumericUpDown[] Row(int y,decimal x,decimal b,decimal z,int digits=1)
        {
            var values=new[]{x,b,z};
            var row=new NumericUpDown[3];
            for(int i=0;i<3;i++)
                row[i]=Number(tools,123+75*i,y,71,values[i],-9999,9999,digits);
            return row;
        }
        static Vec Read(NumericUpDown[] row)
        {
            return new Vec((double)row[0].Value,(double)row[1].Value,(double)row[2].Value);
        }
        void Toolbar()
        {
            choice.Items.AddRange(new[]{"Зубчатый фланец","Буква Р"});
            choice.DropDownStyle=ComboBoxStyle.DropDownList;
            Place(top,choice,12,13,161,28);
            Caption(top,"Seed",190,16,43);
            seed=Number(top,235,13,111,17,int.MinValue,int.MaxValue,0);
            generate=ActionButton(top,"Сгенерировать",355,10,132,delegate
            {
                currentSeed=(int)seed.Value;
                Build(false);
            });
            Caption(top,"Слоёв",505,16,50);
            layers=Number(top,558,13,57,1,1,64,0);
            wire.Text="Каркас";
            Place(top,wire,646,12,87,27);
            ActionButton(top,"Вернуть камеру",750,10,145,delegate { views[0].ResetCamera(); });
            choice.SelectedIndexChanged+=delegate
            {
                bool flange=choice.SelectedIndex==0;
                seed.Enabled=generate.Enabled=layers.Enabled=flange;
                wire.Checked=!flange;
                if(flange) currentSeed=(int)seed.Value;
                Build(false);
            };
            wire.CheckedChanged+=delegate { UpdateViews(); };
            layers.ValueChanged+=delegate { if(choice.SelectedIndex==0) Build(true); };
        }

        void Operations()
        {
            Caption(tools,"Операция",12,9,104,true);
            for(int i=0;i<3;i++) Caption(tools,"XYZ"[i].ToString(),150+75*i,9,30,true);
            move=Row(36,40,0,0);
            scale=Row(70,1,1,1,2);
            angles=Row(104,0,0,90);
            ActionButton(tools,"Перенести",9,33,107,delegate { Apply(delegate {return Mat.Move(Read(move));}); });
            ActionButton(tools,"Масштаб",9,67,107,delegate { Apply(delegate {return Mat.Scale(Read(scale));}); });
            ActionButton(tools,"Поворот, °",9,101,107,delegate { Apply(delegate
            {
                Vec a=Read(angles);
                return Mat.Rotate(new Vec(0,0,1),a.Z)*Mat.Rotate(new Vec(0,1,0),a.Y)*Mat.Rotate(new Vec(1,0,0),a.X);
            }); });
            Caption(tools,"Произвольная ось",12,148,165,true);
            axis.Text="Показать ось";
            Place(tools,axis,204,144,137,26);
            Caption(tools,"Точка P1",13,179,106);
            Caption(tools,"Точка P2",13,211,106);
            p1=Row(176,30,0,0); p2=Row(208,30,60,80);
            Caption(tools,"Угол, °",13,248,65);
            angle=Number(tools,81,245,78,90,-3600,3600,1);
            ActionButton(tools,"Вращать вокруг оси",169,242,175,delegate
            {
                axis.Checked=true;
                Apply(delegate { return Mat.Around(Read(p1),Read(p2),(double)angle.Value); });
            });
            Caption(tools,"Свет (X, Y, Z)",12,292,110,true);
            light=Row(290,5,-5,10);
            axis.CheckedChanged+=delegate { UpdateViews(); };
            foreach(var row in new[]{p1,p2,light})
                foreach(var n in row) n.ValueChanged+=delegate { UpdateViews(); };

            ActionButton(tools,"Сброс преобразований",10,330,334,delegate
            {
                scene.Transform(Mat.Identity());
                axis.Checked=false;
                views[0].ResetCamera();
                UpdateViews();
            });
            Caption(tools,"Матрица модели 4 × 4",12,370,315,true);
            for(int i=0;i<4;i++)
                for(int j=0;j<4;j++)
                {
                    var cell=new Label {Font=numbers,TextAlign=ContentAlignment.MiddleCenter,
                        BackColor=Color.FromArgb(238,244,249)};
                    matrix[i,j]=cell;
                    Place(tools,cell,10+84*j,394+i*26,82,24);
                }
            error.ForeColor=Color.FromArgb(160,52,20);
            Place(tools,error,12,501,331,24);
        }

        void Arrange()
        {
            top.SetBounds(0,0,ClientSize.Width,51);
            info.SetBounds(0,ClientSize.Height-60,ClientSize.Width,60);
            stats.Width=details.Width=ClientSize.Width-24;
            int h=ClientSize.Height-127, width=ClientSize.Width-378;
            int secondary=Math.Max(219,(int)(width*0.325));
            tools.SetBounds(ClientSize.Width-361,59,353,h);
            views[0].SetBounds(8,59,width-secondary-8,h);
            for(int i=0;i<3;i++)
            {
                int y=i*(h+8)/3;
                views[i+1].SetBounds(8+width-secondary,59+y,secondary,(i+1)*(h+8)/3-y-8);
            }
        }

        void Build(bool keep)
        {
            Mat old=keep && scene!=null ? scene.Model : Mat.Identity();
            Mesh mesh=choice.SelectedIndex==0 ? Mesh.Flange(currentSeed,(int)layers.Value) : Mesh.Letter();
            scene=new Scene(mesh);
            if(keep) scene.Transform(old);
            foreach(View view in views) view.Scene=scene;
            if(!keep)
            {
                axis.Checked=false;
                views[0].ResetCamera();
            }
            UpdateViews();
        }
        void Apply(Func<Mat> getMatrix)
        {
            try
            {
                scene.Transform(getMatrix()*scene.Model);
                UpdateViews();
            }
            catch(ArgumentException e) { error.Text=e.Message; }
        }
        void UpdateViews()
        {
            if(scene==null) return;
            Mesh mesh=scene.Shape;
            Vec source=Read(light);
            bool dark=source.Length<1e-9;
            error.Text=dark ? "Задайте ненулевое направление света." : "";
            if(axis.Checked && (Read(p1)-Read(p2)).Length<1e-9)
                error.Text="Задайте две разные точки оси.";
            details.Text=mesh.Description;
            stats.Text=String.Format("V = {0}     E = {1}     F = {2}      •      V − E + F = {3}   {4}      •      Центр {5}      •      Площадь {6:0.000}",
                scene.Points.Length,mesh.Edges.Count,mesh.Triangles.Count,mesh.Euler,
                mesh.Closed ? "✓" : "Ошибка сетки",scene.Center,scene.Area);
            stats.ForeColor=mesh.Closed ? Color.FromArgb(15,102,86) : Color.Firebrick;
            for(int i=0;i<4;i++)
                for(int j=0;j<4;j++)
                {
                    double x=scene.Model.A[i,j];
                    string number=Math.Abs(x)<1e-10 ? "0" : x.ToString("0.####");
                    if(number.Length>9 || (number=="0" && Math.Abs(x)>=1e-10)) number=x.ToString("G4");
                    matrix[i,j].Text=number;
                }
            foreach(View view in views)
            {
                view.Light=dark ? new Vec(0,0,0) : source.Unit();
                view.ShowAxis=axis.Checked;
                view.P1=Read(p1); view.P2=Read(p2);
                view.Wire=wire.Checked;
                view.Invalidate();
            }
        }
    }
}
