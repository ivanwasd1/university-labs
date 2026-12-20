using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace Lab6
{
    public class View : Control
    {
        // 0 — перспектива, 1 — Oxy, 2 — Oxz, 3 — Oyz.
        readonly int plane;
        readonly Font small=new Font("Segoe UI",12,GraphicsUnit.Pixel);
        readonly Font title=new Font("Segoe UI",14,FontStyle.Bold,GraphicsUnit.Pixel);
        static readonly Color Ink=Color.FromArgb(28,52,70);
        static readonly Color[] Axes={Color.FromArgb(174,58,52),Color.FromArgb(22,126,85),Color.FromArgb(55,98,184)};
        public Scene Scene;
        public bool Wire,ShowAxis;
        public Vec Light,P1,P2;
        Vec eye,target,normal;
        Vec[] projected;
        double yaw,pitch,distance,scale,x0,y0;
        Mat camera;
        Point previous;
        Raster raster;

        public View(int type)
        {
            plane=type;
            DoubleBuffered=true;
            ResizeRedraw=true;
            BackColor=Color.White;
            if(plane==0)
            {
                Cursor=Cursors.Hand;
                MouseEnter+=delegate { if(FindForm().ContainsFocus) Focus(); };
            }
        }

        public void ResetCamera()
        {
            yaw=0.40; pitch=-0.30;
            target=Middle();
            distance=Scene.Radius*3.3;
            Invalidate();
        }

        Vec Middle()
        {
            Vec lo=Scene.Points[0],hi=lo;
            foreach(Vec p in Scene.Points)
            {
                lo.X=Math.Min(lo.X,p.X); lo.Y=Math.Min(lo.Y,p.Y); lo.Z=Math.Min(lo.Z,p.Z);
                hi.X=Math.Max(hi.X,p.X); hi.Y=Math.Max(hi.Y,p.Y); hi.Z=Math.Max(hi.Z,p.Z);
            }
            return (lo+hi)*0.5;
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if(plane!=0 || e.Button!=MouseButtons.Left) return;
            Focus();
            target=Middle();
            previous=e.Location;
            Capture=true;
        }
        protected override void OnMouseMove(MouseEventArgs e)
        {
            if(plane!=0 || !Capture || e.Button!=MouseButtons.Left) return;
            yaw-=(e.X-previous.X)*0.012;
            pitch=Math.Max(-1.55,Math.Min(1.55,pitch+(e.Y-previous.Y)*0.012));
            previous=e.Location;
            Invalidate();
        }
        protected override void OnMouseUp(MouseEventArgs e) { Capture=false; }
        protected override void OnMouseWheel(MouseEventArgs e)
        {
            if(plane!=0 || Scene==null) return;
            distance=Math.Max(Scene.Radius*1.15,Math.Min(30*Scene.Radius,distance*Math.Pow(1.12,-e.Delta/120.0)));
            Invalidate();
        }

        Vec Ortho(Vec p)
        {
            if(plane==1) return new Vec(p.X,p.Y,-p.Z);
            if(plane==2) return new Vec(p.X,p.Z,p.Y);
            return new Vec(p.Y,p.Z,-p.X);
        }
        void Orthographic()
        {
            normal=plane==1 ? new Vec(0,0,1) : plane==2 ? new Vec(0,-1,0) : new Vec(1,0,0);
            double l=double.MaxValue, r=double.MinValue, b=l,t=r;
            foreach(Vec point in Scene.Points)
            {
                Vec p=Ortho(point);
                l=Math.Min(l,p.X); r=Math.Max(r,p.X); b=Math.Min(b,p.Y); t=Math.Max(t,p.Y);
            }
            scale=Math.Min((Width-54)/Math.Max(1e-9,r-l),(Height-53)/Math.Max(1e-9,t-b));
            x0=Width/2.0-(l+r)*scale/2;
            y0=Height/2.0+9+(b+t)*scale/2;
        }

        void Perspective()
        {
            Vec direction=new Vec(Math.Sin(yaw)*Math.Cos(pitch),Math.Sin(pitch),Math.Cos(yaw)*Math.Cos(pitch),0);
            double aspect=(double)Width/Height;
            double d=distance/Math.Min(1,aspect);
            // Плоскости Near и Far охватывают модель даже при увеличении.
            foreach(Vec p in Scene.Points) d=Math.Max(d,1.10*(p-target).Length);
            eye=target+direction*d;
            Mat view=Mat.LookAt(eye,target,new Vec(0,1,0));
            camera=Mat.Perspective(44,aspect,0.02*d,3*d)*view;
        }
        Vec Project(Vec p)
        {
            if(plane!=0)
            {
                Vec a=Ortho(p);
                return new Vec(x0+a.X*scale,y0-a.Y*scale,a.Z);
            }
            Vec q=camera*p;
            return new Vec((1+q.X/q.W)*Width/2,(1-q.Y/q.W)*Height/2,q.Z/q.W);
        }

        void Solid(Graphics g)
        {
            if(raster==null || raster.Width!=Width || raster.Height!=Height)
            {
                if(raster!=null) raster.Dispose();
                raster=new Raster(Width,Height);
            }
            raster.Clear();
            for(int i=0;i<Scene.Normals.Length;i++)
            {
                Face f=Scene.Shape.Triangles[i];
                Vec n=Scene.Normals[i];
                Vec toEye=plane==0 ? eye-Scene.Points[f.A] : normal;
                if(n.Dot(toEye)<=0) continue;
                double k=Math.Max(0,n.Dot(Light));
                int color=Color.FromArgb((int)(68*k),(int)(188*k),(int)(244*k)).ToArgb();
                raster.Triangle(projected[f.A],projected[f.B],projected[f.C],color);
            }
            raster.Show(g);
        }

        void Wireframe(Graphics g)
        {
            using(var pen=new Pen(Color.FromArgb(17,95,141),plane==0 ? 1.65f : 1.15f))
                foreach(Edge edge in Scene.Shape.Frame)
                {
                    Vec a=projected[edge.A],b=projected[edge.B];
                    g.DrawLine(pen,(float)a.X,(float)a.Y,(float)b.X,(float)b.Y);
                }
        }

        void Label(Graphics g,string s,int x,int y,Color color,Font font)
        {
            TextRenderer.DrawText(g,s,font,new Point(x,y),color,TextFormatFlags.NoPadding);
        }
        void Grid(Graphics g)
        {
            int h=plane==3?1:0, v=plane==1?1:2;
            double unit=Math.Pow(10,Math.Floor(Math.Log10(30/scale)));
            double step=unit*scale;
            if(step<30) step*=2;
            if(step<30) step*=2.5;
            if(step<30) step*=2;
            using(var pen=new Pen(Color.FromArgb(226,233,240)))
            {
                for(double x=x0%step;x<Width;x+=step) g.DrawLine(pen,(float)x,24,(float)x,Height);
                for(double y=y0%step;y<Height;y+=step)
                    if(y>=24) g.DrawLine(pen,0,(float)y,Width,(float)y);
            }
            float ax=(float)Math.Max(9,Math.Min(Width-14,x0));
            float ay=(float)Math.Max(32,Math.Min(Height-10,y0));
            using(var px=new Pen(Axes[h],1.25f))
            using(var py=new Pen(Axes[v],1.25f))
            {
                px.EndCap=py.EndCap=LineCap.ArrowAnchor;
                g.DrawLine(px,0,ay,Width-4,ay);
                g.DrawLine(py,ax,Height,ax,26);
            }
            Label(g,"XYZ"[h].ToString(),Width-17,(int)ay-19,Axes[h],small);
            Label(g,"XYZ"[v].ToString(),(int)ax+3,25,Axes[v],small);
            string[] names={"","Oxy","Oxz","Oyz"};
            Label(g,names[plane],9,3,Ink,title);
            Label(g,"Шаг "+(step/scale).ToString("G4"),Width-85,4,Ink,small);
        }

        void Directions(Graphics g)
        {
            Vec[] axes={new Vec(1,0,0,0),new Vec(0,1,0,0),new Vec(0,0,1,0)};
            for(int i=0;i<3;i++)
            {
                Vec a=camera*axes[i];
                double x=a.X*Width/Height,y=-a.Y;
                float cx=62,cy=Height-65;
                using(var pen=new Pen(Axes[i],2))
                {
                    pen.EndCap=LineCap.ArrowAnchor;
                    g.DrawLine(pen,cx,cy,cx+(float)(x*15),cy+(float)(y*15));
                }
                Label(g,"XYZ"[i].ToString(),(int)(cx+21*x)-5,(int)(cy+21*y)-9,Axes[i],title);
            }
        }

        void Axis(Graphics g)
        {
            if((P1-P2).Length<1e-9) return;
            Vec a=camera*P1,b=camera*P2;
            // Прямая через две однородные точки в плоскости изображения.
            double u=(a.Y*b.W-a.W*b.Y)*2/Width, v=(a.W*b.X-a.X*b.W)*(-2)/Height;
            double w=a.X*b.Y-a.Y*b.X;
            double len=Math.Sqrt(u*u+v*v);
            if(len<1e-10) return;
            u/=len; v/=len; w/=len;
            double x=Width/2.0-w*u, y=Height/2.0-w*v, d=Width+Height;
            if(Math.Abs(w)>d) return;
            Color color=Color.FromArgb(217,98,24);
            using(var pen=new Pen(color,2))
            {
                pen.DashStyle=DashStyle.Dash;
                g.DrawLine(pen,(float)(x-v*d),(float)(y+u*d),(float)(x+v*d),(float)(y-u*d));
            }
            int i=0;
            foreach(Vec p in new[]{P1,P2})
            {
                i++;
                if((camera*p).W<=1e-8) continue;
                Vec s=Project(p);
                if(s.X<0 || s.Y<0 || s.X>Width || s.Y>Height) continue;
                using(var brush=new SolidBrush(color)) g.FillEllipse(brush,(float)s.X-4,(float)s.Y-4,8,8);
                TextRenderer.DrawText(g,"P"+i,small,new Point((int)s.X+5,(int)s.Y-10),color,Color.White);
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            if(Scene==null || Width<64 || Height<64) return;
            Graphics g=e.Graphics;
            g.SmoothingMode=SmoothingMode.AntiAlias;
            if(plane==0) Perspective();
            else { Orthographic(); Grid(g); }
            if(projected==null || projected.Length!=Scene.Points.Length) projected=new Vec[Scene.Points.Length];
            for(int i=0;i<projected.Length;i++) projected[i]=Project(Scene.Points[i]);
            if(Wire) Wireframe(g); else Solid(g);
            if(plane==0)
            {
                if(ShowAxis)
                {
                    g.SetClip(new Rectangle(0,30,Width,Height-60));
                    Axis(g);
                    g.ResetClip();
                }
                Directions(g);
                Label(g,"Перспектива",14,11,Ink,title);
                Label(g,"Мышь — поворот камеры     Колесо — масштаб",Width-283,Height-26,Ink,small);
            }
            using(var p=new Pen(Color.FromArgb(216,224,232))) g.DrawRectangle(p,0,0,Width-1,Height-1);
        }

        protected override void Dispose(bool disposing)
        {
            if(disposing)
            {
                if(raster!=null) raster.Dispose();
                small.Dispose(); title.Dispose();
            }
            base.Dispose(disposing);
        }
    }
}
