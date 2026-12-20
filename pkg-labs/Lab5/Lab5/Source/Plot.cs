using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace Clipping
{
    public partial class Plot : Control
    {
        public bool Dynamic,Playing,Liang=true;
        public double Fps;
        public Action Pause;
        public QuadTree Tree;
        Examples data;
        const int Side=270, Footer=42;
        Rectangle Field { get { return new Rectangle(0,1,Width-Side,Height-Footer-1); } }
        double scale=1, time, startTime;
        P center, offset;
        int selected;
        enum Drag { None, Pan, Window, Corner, Line, Start, End, Vertex, Polygon }
        Drag drag;
        P previous;
        int ringIndex,index;

        public Plot()
        {
            DoubleBuffered=true;
            ResizeRedraw=true;
            BackColor=Color.White;
            MouseEnter+=delegate { if(FindForm().ContainsFocus) Focus(); };
        }

        public void LoadScene(Examples example,bool dynamicScene)
        {
            data=example;
            Dynamic=dynamicScene;
            selected=0;
            time=0;
            if(Dynamic && Tree==null) Tree=new QuadTree(Benchmark.Total);
            Fit();
        }

        public void StartMotion()
        {
            startTime=time;
            offset=data.Window.Center-QuadTree.Window(time).Center;
        }
        public void Advance(double seconds)
        {
            time=startTime+seconds;
            P target=QuadTree.Window(time).Center+offset;
            data.Window=data.Window.Move(target-data.Window.Center);
        }

        public void Fit()
        {
            Box b=data.Window;
            Action<P> add=delegate(P p)
            {
                b.L=Math.Min(b.L,p.X); b.B=Math.Min(b.B,p.Y);
                b.R=Math.Max(b.R,p.X); b.T=Math.Max(b.T,p.Y);
            };
            foreach(Line s in data.Lines) { add(s.A); add(s.B); }
            foreach(P[] ring in data.Rings) foreach(P p in ring) add(p);
            center=b.Center;
            if(Dynamic) scale=Math.Max(0.2,Math.Min(Field.Width/820.0,Field.Height/510.0));
            else scale=Math.Max(0.000001,Math.Min((Field.Width-102)/b.W,(Field.Height-85)/b.H));
            Invalidate();
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            if(data!=null && Field.Width>140 && Field.Height>140) Fit();
        }

        PointF Pixel(P p)
        {
            return new PointF((float)(Field.Width/2.0+(p.X-center.X)*scale),
                              (float)(Field.Height/2.0-(p.Y-center.Y)*scale));
        }
        P World(Point p)
        {
            return new P(center.X+(p.X-Field.Width/2.0)/scale,center.Y-(p.Y-Field.Height/2.0)/scale);
        }
        bool Hit(P p,Line s)
        {
            P v=s.B-s.A;
            if(s.A.Near(s.B)) return (p-s.A).Length*scale<8;
            double t=((p.X-s.A.X)*v.X+(p.Y-s.A.Y)*v.Y)/(v.X*v.X+v.Y*v.Y);
            return (p-(s.A+v*Math.Min(1,Math.Max(0,t)))).Length*scale<7;
        }
        protected override void OnMouseWheel(MouseEventArgs e)
        {
            if(!Field.Contains(e.Location)) return;
            P p=World(e.Location);
            double k=e.Delta>0?1.17:1/1.17;
            if((ModifierKeys&Keys.Shift)!=0)
            {
                Box b=data.Window;
                P c=b.Center;
                if(b.W*k*scale>=16 && b.H*k*scale>=16)
                {
                    double dx=b.W*k/2,dy=b.H*k/2;
                    data.Window=new Box(c.X-dx,c.Y-dy,c.X+dx,c.Y+dy);
                }
            }
            else
            {
                double min=Dynamic?Field.Width/1450.0:0.000001;
                scale=Math.Min(1e8,Math.Max(min,scale*k));
                center+=p-World(e.Location);
            }
            Invalidate();
        }

        Drag Pick(P p)
        {
            P[] corners=data.Window.Corners();
            for(int i=0;i<4;i++)
                if((p-corners[i]).Length*scale<9) { index=i; return Drag.Corner; }
            for(int i=0;i<data.Lines.Count;i++)
            {
                Line s=data.Lines[i];
                if((p-s.A).Length*scale<9) { selected=i; return Drag.Start; }
                if((p-s.B).Length*scale<9) { selected=i; return Drag.End; }
            }
            for(int i=0;i<data.Lines.Count;i++)
                if(Hit(p,data.Lines[i])) { selected=i; return Drag.Line; }
            for(int k=0;k<data.Rings.Count;k++)
            {
                P[] ring=data.Rings[k];
                for(int i=0;i<ring.Length;i++)
                    if((ring[i]-p).Length*scale<9) { ringIndex=k; index=i; return Drag.Vertex; }
                for(int i=0;i<ring.Length;i++)
                    if(Hit(p,new Line(ring[i],ring[(i+1)%ring.Length]))) return Drag.Polygon;
            }
            return data.Window.Code(p)==0 ? Drag.Window : Drag.Pan;
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if(!Field.Contains(e.Location)) return;
            Focus();
            Pause();
            previous=World(e.Location);
            drag=e.Button==MouseButtons.Right ? Drag.Pan : Pick(previous);
            Cursor=Cursors.SizeAll;
            Capture=true;
            Invalidate();
        }
        protected override void OnMouseMove(MouseEventArgs e)
        {
            if(drag==Drag.None || !Capture) return;
            P p=World(e.Location),d=p-previous;
            Box b=data.Window;
            switch(drag)
            {
                case Drag.Pan: center-=d; break;
                case Drag.Window: data.Window=b.Move(d); break;
                case Drag.Corner:
                    double min=14/scale;
                    if(index==0 || index==3) b.L=Math.Min(p.X,b.R-min); else b.R=Math.Max(p.X,b.L+min);
                    if(index<2) b.B=Math.Min(p.Y,b.T-min); else b.T=Math.Max(p.Y,b.B+min);
                    data.Window=b;
                    break;
                case Drag.Start: data.Lines[selected]=new Line(p,data.Lines[selected].B); break;
                case Drag.End: data.Lines[selected]=new Line(data.Lines[selected].A,p); break;
                case Drag.Line: data.Lines[selected]=data.Lines[selected].Move(d); break;
                case Drag.Vertex: data.Rings[ringIndex][index]=p; break;
                case Drag.Polygon:
                    foreach(P[] ring in data.Rings)
                        for(int i=0;i<ring.Length;i++) ring[i]+=d;
                    break;
            }
            previous=World(e.Location);
            Invalidate();
        }
        protected override void OnMouseUp(MouseEventArgs e)
        {
            drag=Drag.None;
            Capture=false;
            Cursor=Cursors.Default;
        }
    }
}
