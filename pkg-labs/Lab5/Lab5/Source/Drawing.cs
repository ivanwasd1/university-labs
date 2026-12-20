using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace Clipping
{
    public partial class Plot
    {
        static readonly Color Ink=Color.FromArgb(28,48,64), Muted=Color.FromArgb(76,97,114);
        static readonly Color Blue=Color.FromArgb(45,94,197), Green=Color.FromArgb(0,124,102);
        static readonly Color Grey=Color.FromArgb(129,144,160), Grid=Color.FromArgb(230,235,240);
        readonly Font normal=new Font("Segoe UI",15,GraphicsUnit.Pixel);
        readonly Font small=new Font("Segoe UI",13,GraphicsUnit.Pixel);
        readonly Font heading=new Font("Segoe UI",18,FontStyle.Bold,GraphicsUnit.Pixel);
        readonly Font large=new Font("Segoe UI",23,FontStyle.Bold,GraphicsUnit.Pixel);
        int X { get { return Field.Width+18; } }
        void TextAt(Graphics g,string text,int x,int y,Font font,Color color)
        {
            TextRenderer.DrawText(g,text,font,new Point(x,y),color,
                TextFormatFlags.NoPadding|TextFormatFlags.NoPrefix|TextFormatFlags.PreserveGraphicsClipping);
        }
        void Row(Graphics g,int y,string name,string value)
        {
            TextAt(g,name,X,y,normal,Muted);
            int w=TextRenderer.MeasureText(value,normal).Width;
            TextAt(g,value,Width-10-w,y,normal,Ink);
        }
        void Rule(Graphics g,int y)
        {
            using(var pen=new Pen(Color.FromArgb(213,222,231))) g.DrawLine(pen,X,y,Width-18,y);
        }

        void Axes(Graphics g,Box view)
        {
            double unit=Math.Pow(10,Math.Floor(Math.Log10(43/scale)));
            double step=unit;
            if(step*scale<43) step=2*unit;
            if(step*scale<43) step=5*unit;
            if(step*scale<43) step=10*unit;
            int w=Field.Width,h=Field.Height;
            PointF zero=Pixel(new P());
            using(var thin=new Pen(Grid))
            using(var axis=new Pen(Grey))
            {
                double firstX=Math.Ceiling(view.L/step)*step, firstY=Math.Ceiling(view.B/step)*step;
                for(int i=0;i<=w/(step*scale)+1;i++)
                {
                    double x=firstX+i*step;
                    int px=(int)Pixel(new P(x,0)).X;
                    g.DrawLine(Math.Abs(x)<Clip.Eps?axis:thin,px,0,px,h);
                    int y=(int)Math.Max(7,Math.Min(h-23,zero.Y+4));
                    if(px<w-28) TextAt(g,Math.Round(x,9).ToString("G5"),px+3,y,small,Muted);
                }
                for(int i=0;i<=h/(step*scale)+1;i++)
                {
                    double y=firstY+i*step;
                    int py=(int)Pixel(new P(0,y)).Y;
                    g.DrawLine(Math.Abs(y)<Clip.Eps?axis:thin,0,py,w,py);
                    int x=(int)Math.Max(6,Math.Min(w-48,zero.X+5));
                    if(Math.Abs(y)>Clip.Eps && py>18) TextAt(g,Math.Round(y,9).ToString("G5"),x,py-18,small,Muted);
                }
            }
            TextAt(g,"x",w-18,(int)Math.Max(3,Math.Min(h-24,zero.Y-24)),normal,Ink);
            TextAt(g,"y",(int)Math.Max(4,Math.Min(w-20,zero.X-17)),4,normal,Ink);
        }
        void Stroke(Graphics g,Pen pen,Line s)
        {
            PointF a=Pixel(s.A), b=Pixel(s.B);
            g.DrawLine(pen,a,b);
        }
        void Dot(Graphics g,P point,Color color,float r)
        {
            PointF p=Pixel(point);
            using(var b=new SolidBrush(color)) g.FillEllipse(b,p.X-r,p.Y-r,2*r,2*r);
        }
        void Window(Graphics g,bool handles)
        {
            P[] corners=data.Window.Corners();
            using(var pen=new Pen(Blue,2))
            {
                if(!handles) g.DrawPolygon(pen,Array.ConvertAll(corners,Pixel));
                else foreach(P p in corners)
                {
                    PointF a=Pixel(p);
                    g.FillRectangle(Brushes.White,a.X-4,a.Y-4,8,8);
                    g.DrawRectangle(pen,a.X-4,a.Y-4,8,8);
                }
            }
        }

        void Lines(Graphics g)
        {
            Stats lb=new Stats(),co=new Stats();
            string from="",to="";
            using(var original=new Pen(Grey,2))
            using(var visible=new Pen(Green,4))
            {
                foreach(Line s in data.Lines)
                {
                    Stroke(g,original,s);
                    Dot(g,s.A,Grey,4); Dot(g,s.B,Grey,4);
                }
                Window(g,false);
                Window(g,true);
                for(int i=0;i<data.Lines.Count;i++)
                {
                    Line a,b,s=data.Lines[i];
                    bool ok1=Clip.Liang(s,data.Window,ref lb,out a);
                    bool ok2=Clip.Cohen(s,data.Window,ref co,out b);
                    Line part=Liang?a:b;
                    bool ok=Liang?ok1:ok2;
                    if(ok)
                    {
                        Stroke(g,visible,part);
                        Dot(g,part.A,Green,part.A.Near(part.B)?4:3);
                        Dot(g,part.B,Green,3);
                    }
                    if(i==selected)
                    {
                        from=s.A+" → "+s.B;
                        to=ok?(part.A.Near(part.B)?part.A.ToString():part.A+" → "+part.B):"Вне окна";
                        if(ok && !part.A.Near(part.B)) { Dot(g,part.A,Green,5); Dot(g,part.B,Green,5); }
                    }
                }
            }
            g.ResetClip();
            TextAt(g,"Видимые отрезки",X,18,heading,Ink);
            TextAt(g,(Liang?lb.Visible:co.Visible)+" из "+data.Lines.Count,X,46,large,Green);
            if(data.Lines.Count!=0)
            {
                TextAt(g,"Отрезок "+(selected+1),X,92,normal,Muted);
                TextAt(g,from,X,116,normal,Ink);
                TextAt(g,"После отсечения",X,149,normal,Muted);
                TextAt(g,to,X,173,normal,Green);
            }
            Rule(g,213);
            TextAt(g,"Сравнение методов",X,230,heading,Ink);
            TextAt(g,"Л–Б",X+136,269,normal,Liang?Blue:Muted);
            TextAt(g,"С–К",X+198,269,normal,Liang?Muted:Blue);
            string[] labels={"Шаги","Умножения","Деления"};
            int[] left={lb.Steps,lb.Mul,lb.Div}, right={co.Steps,co.Mul,co.Div};
            for(int i=0;i<3;i++)
            {
                int y=298+28*i;
                TextAt(g,labels[i],X,y,normal,Ink);
                TextAt(g,left[i].ToString(),X+136,y,normal,Ink);
                TextAt(g,right[i].ToString(),X+198,y,normal,Ink);
            }
            TextAt(g,"Л–Б проверяет границу за шаг.\nС–К проверяет коды концов.",X,391,small,Muted);
        }

        void Polygon(Graphics g)
        {
            var clipped=WeilerAtherton.Intersect(data.Rings,data.Window);
            int parts=0, holes=0;
            double total=0;
            using(var path=new GraphicsPath(FillMode.Alternate))
            using(var fill=new SolidBrush(Color.FromArgb(77,26,183,150)))
            using(var original=new Pen(Grey,2))
            using(var result=new Pen(Green,3))
            {
                foreach(P[] ring in clipped)
                {
                    double area=WeilerAtherton.Area(ring);
                    total+=area;
                    if(area>Clip.Eps*Clip.Eps) parts++; else holes++;
                    path.AddPolygon(Array.ConvertAll(ring,Pixel));
                }
                if(path.PointCount>0) g.FillPath(fill,path);
                foreach(P[] ring in data.Rings)
                {
                    g.DrawPolygon(original,Array.ConvertAll(ring,Pixel));
                    foreach(P p in ring) Dot(g,p,Grey,4);
                }
                Window(g,false);
                if(path.PointCount>0) g.DrawPath(result,path);
                Window(g,true);
            }
            g.ResetClip();
            TextAt(g,"Площадь пересечения",X,18,heading,Ink);
            TextAt(g,total.ToString("0.###")+" кв. ед.",X,46,large,Green);
            Row(g,100,"Отдельных частей",parts.ToString());
            Row(g,131,"Отверстий",holes.ToString());
            Rule(g,170);
            TextAt(g,"Контуры результата",X,188,heading,Ink);
            int y=226;
            foreach(P[] ring in clipped)
            {
                double area=WeilerAtherton.Area(ring);
                Row(g,y,area>Clip.Eps*Clip.Eps?"Внешний":"Отверстие",area.ToString("+0.###;-0.###;0"));
                y+=28;
            }
            if(clipped.Count==0) TextAt(g,"Нет общей области",X,y,normal,Muted);
            TextAt(g,"Площадь отверстий вычитается.\nВнутренняя область определяется\nпо правилу чётности.",X,360,small,Muted);
        }

        void Motion(Graphics g,Box view)
        {
            P phase=QuadTree.Phase(time);
            QuadTree.Result r;
            g.SmoothingMode=SmoothingMode.None;
            using(var original=new Pen(Color.FromArgb(193,202,213)))
            using(var visible=new Pen(Green,2))
            {
                Tree.Originals(view,phase,delegate(Line s) { Stroke(g,original,s); });
                r=Tree.Query(data.Window,phase,QuadTree.Depth,Liang,
                    delegate(Line s) { Stroke(g,visible,s); });
            }
            Window(g,false);
            Window(g,true);
            g.ResetClip();
            TextAt(g,"Дерево квадрантов",X,18,heading,Ink);
            TextAt(g,Playing?(Fps>0?Fps.ToString("F1")+" FPS":"Замер FPS…"):"Пауза",X,46,large,Green);
            Row(g,97,"Глубина дерева",QuadTree.Depth.ToString());
            Row(g,125,"Всего отрезков","500 000");
            Row(g,153,"Проверено",r.Checked.ToString());
            Row(g,181,"Отсеяно по AABB",r.Rejected.ToString());
            Row(g,209,"Видно в окне",r.Count.Visible.ToString());
            Rule(g,247);
            TextAt(g,Liang?"Лианг–Барски":"Сазерленд–Коэн",X,262,heading,Ink);
            Row(g,300,"Шаги",r.Count.Steps.ToString());
            Row(g,328,"Умножения",r.Count.Mul.ToString());
            Row(g,356,"Деления",r.Count.Div.ToString());
            TextAt(g,"«Замеры» сравнивают глубину\nи плотность для Лианга–Барски.",X,396,small,Muted);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            if(data==null || Field.Width<100 || Field.Height<100) return;
            Graphics g=e.Graphics;
            using(var bg=new SolidBrush(Color.FromArgb(244,247,250)))
                g.FillRectangle(bg,Field.Width,0,Side,Height);
            P lo=World(new Point(0,Field.Height)), hi=World(new Point(Field.Width,0));
            Box view=new Box(lo.X,lo.Y,hi.X,hi.Y);
            g.SetClip(Field);
            Axes(g,view);
            g.SmoothingMode=SmoothingMode.AntiAlias;
            if(Dynamic) Motion(g,view);
            else if(data.Rings.Count==0) Lines(g);
            else Polygon(g);
            int y=Height-35;
            TextAt(g,"●  Исходные данные",16,y,normal,Muted);
            TextAt(g,"●  Окно",195,y,normal,Blue);
            TextAt(g,"●  Видимая часть",285,y,normal,Green);
            Box w=data.Window;
            TextAt(g,w.Corners()[0]+"  —  "+w.Corners()[2],457,y,small,Muted);
            using(var pen=new Pen(Grid))
            {
                g.DrawLine(pen,0,0,Width,0);
                g.DrawLine(pen,0,Field.Height,Field.Width,Field.Height);
                g.DrawLine(pen,Field.Width,0,Field.Width,Height);
            }
            if(Height>=535)
            {
                Rule(g,Height-91);
                TextAt(g,"Тяните рамку, углы и линии мышью.\nКолесо меняет масштаб.\nShift + колесо меняет размер окна.",X,Height-77,small,Muted);
            }
        }

        protected override void Dispose(bool disposing)
        {
            if(disposing) { normal.Dispose(); small.Dispose(); heading.Dispose(); large.Dispose(); }
            base.Dispose(disposing);
        }
    }
}
