using System;

namespace Clipping
{
    public struct P
    {
        public double X, Y;
        public P(double x, double y) { X=x; Y=y; }
        public static P operator +(P a, P b) { return new P(a.X+b.X,a.Y+b.Y); }
        public static P operator -(P a, P b) { return new P(a.X-b.X,a.Y-b.Y); }
        public static P operator *(P a, double k) { return new P(a.X*k,a.Y*k); }
        public double Length { get { return Math.Sqrt(X*X+Y*Y); } }
        public bool Near(P b) { return Math.Abs(X-b.X)<=Clip.Eps && Math.Abs(Y-b.Y)<=Clip.Eps; }
        public override string ToString() { return String.Format("({0:0.##}; {1:0.##})",X,Y); }
    }

    public struct Line
    {
        public P A, B;
        public Line(P a, P b) { A=a; B=b; }
        public Line(double x,double y,double u,double v) : this(new P(x,y),new P(u,v)) {}
        public Line Move(P d) { return new Line(A+d,B+d); }
    }

    public struct Box
    {
        public double L, B, R, T;
        public Box(double left,double bottom,double right,double top)
        { L=left; B=bottom; R=right; T=top; }
        public double W { get { return R-L; } }
        public double H { get { return T-B; } }
        public P Center { get { return new P((L+R)/2,(B+T)/2); } }
        public Box Move(P d) { return new Box(L+d.X,B+d.Y,R+d.X,T+d.Y); }
        public P[] Corners() { return new[]{new P(L,B),new P(R,B),new P(R,T),new P(L,T)}; }
        public bool Overlaps(Box w)
        {
            return R>=w.L-Clip.Eps && L<=w.R+Clip.Eps && T>=w.B-Clip.Eps && B<=w.T+Clip.Eps;
        }
        public int Code(P p)
        {
            int x = p.X<L-Clip.Eps ? 1 : p.X>R+Clip.Eps ? 2 : 0;
            int y = p.Y<B-Clip.Eps ? 4 : p.Y>T+Clip.Eps ? 8 : 0;
            return x | y;
        }
        public P Snap(P p)
        {
            if(Math.Abs(p.X-L)<=Clip.Eps) p.X=L;
            else if(Math.Abs(p.X-R)<=Clip.Eps) p.X=R;
            if(Math.Abs(p.Y-B)<=Clip.Eps) p.Y=B;
            else if(Math.Abs(p.Y-T)<=Clip.Eps) p.Y=T;
            return p;
        }
    }

    public struct Stats
    {
        public int Steps, Mul, Div, Visible;
    }

    public static class Clip
    {
        public const double Eps=1e-7;

        // Общий бит означает, что габариты отрезка целиком за одной границей.
        public static bool Outside(Line s,Box w) { return (w.Code(s.A) & w.Code(s.B))!=0; }

        static bool Limit(double p,double q,ref double lo,ref double hi,ref Stats count)
        {
            count.Steps++;
            if(Math.Abs(p)<=Eps) return q>=-Eps;
            double t=q/p;
            count.Div++;
            if(p<0) lo=Math.Max(lo,t);
            else hi=Math.Min(hi,t);
            return lo<=hi+Eps;
        }

        public static bool Liang(Line s, Box w, ref Stats c, out Line part)
        {
            part=new Line();
            P a=w.Snap(s.A), b=w.Snap(s.B), v=b-a;
            double lo=0,hi=1;
            if(!Limit(-v.X,a.X-w.L,ref lo,ref hi,ref c) ||
               !Limit( v.X,w.R-a.X,ref lo,ref hi,ref c) ||
               !Limit(-v.Y,a.Y-w.B,ref lo,ref hi,ref c) ||
               !Limit( v.Y,w.T-a.Y,ref lo,ref hi,ref c)) return false;
            P start=w.Snap(a+v*lo), end=w.Snap(a+v*hi);
            c.Mul+=4;
            if(w.Code(start)!=0 || w.Code(end)!=0) return false;
            part=new Line(start,end);
            c.Visible++;
            return true;
        }

        public static bool Cohen(Line s,Box w,ref Stats c,out Line part)
        {
            P a=w.Snap(s.A), b=w.Snap(s.B);
            part=new Line();
            int ca=w.Code(a), cb=w.Code(b);
            while(true)
            {
                c.Steps++;
                if((ca|cb)==0) { part=new Line(a,b); c.Visible++; return true; }
                if((ca&cb)!=0) return false;
                int side=ca!=0 ? ca : cb;
                P v=b-a, q;
                if((side&12)!=0)
                {
                    if(Math.Abs(v.Y)<=Eps) return false;
                    double y=(side&8)!=0 ? w.T : w.B;
                    q=new P(a.X+v.X*(y-a.Y)/v.Y,y);
                }
                else
                {
                    if(Math.Abs(v.X)<=Eps) return false;
                    double x=(side&2)!=0 ? w.R : w.L;
                    q=new P(x,a.Y+v.Y*(x-a.X)/v.X);
                }
                c.Mul++; c.Div++;
                q=w.Snap(q);
                if(ca!=0) { a=q; ca=w.Code(a); }
                else { b=q; cb=w.Code(b); }
            }
        }
    }
}
