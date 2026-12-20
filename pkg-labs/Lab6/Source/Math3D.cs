using System;

namespace Lab6
{
    public struct Vec
    {
        public double X,Y,Z,W;
        public Vec(double x,double y,double z,double w=1) { X=x; Y=y; Z=z; W=w; }
        public static Vec operator +(Vec a,Vec b) { return new Vec(a.X+b.X,a.Y+b.Y,a.Z+b.Z,a.W+b.W); }
        public static Vec operator -(Vec a,Vec b) { return new Vec(a.X-b.X,a.Y-b.Y,a.Z-b.Z,a.W-b.W); }
        public static Vec operator *(Vec v,double k) { return new Vec(v.X*k,v.Y*k,v.Z*k,v.W*k); }
        public double Dot(Vec b) { return X*b.X+Y*b.Y+Z*b.Z; }
        public Vec Cross(Vec b)
        {
            return new Vec(Y*b.Z-Z*b.Y,Z*b.X-X*b.Z,X*b.Y-Y*b.X,0);
        }
        public double Length { get { return Math.Sqrt(Dot(this)); } }
        public Vec Unit()
        {
            double len=Length;
            if(len<1e-12) throw new ArgumentException("Направление должно быть ненулевым.");
            return new Vec(X/len,Y/len,Z/len,0);
        }
        public override string ToString()
        {
            return String.Format("({0:0.###}; {1:0.###}; {2:0.###})",X,Y,Z);
        }
    }

    // Вектор — столбец. Правая матрица действует первой.
    public class Mat
    {
        public readonly double[,] A=new double[4,4];
        public static Mat Identity()
        {
            Mat m=new Mat();
            for(int i=0;i<4;i++) m.A[i,i]=1;
            return m;
        }
        public static Mat operator *(Mat a,Mat b)
        {
            Mat m=new Mat();
            for(int i=0;i<4;i++)
                for(int j=0;j<4;j++)
                    for(int k=0;k<4;k++) m.A[i,j]+=a.A[i,k]*b.A[k,j];
            return m;
        }
        double Row(int i,Vec v)
        {
            return A[i,0]*v.X+A[i,1]*v.Y+A[i,2]*v.Z+A[i,3]*v.W;
        }
        public static Vec operator *(Mat m,Vec v)
        {
            return new Vec(m.Row(0,v),m.Row(1,v),m.Row(2,v),m.Row(3,v));
        }
        public static Mat Move(Vec d)
        {
            Mat m=Identity();
            m.A[0,3]=d.X; m.A[1,3]=d.Y; m.A[2,3]=d.Z;
            return m;
        }
        public static Mat Scale(Vec k)
        {
            Mat m=Identity();
            m.A[0,0]=k.X; m.A[1,1]=k.Y; m.A[2,2]=k.Z;
            return m;
        }
        // Поворот по формуле Родрига.
        public static Mat Rotate(Vec direction,double degrees)
        {
            Vec u=direction.Unit();
            double angle=degrees*Math.PI/180, c=Math.Cos(angle), s=Math.Sin(angle), t=1-c;
            double x=u.X,y=u.Y,z=u.Z;
            Mat m=Identity();
            m.A[0,0]=c+t*x*x;   m.A[0,1]=t*x*y-s*z; m.A[0,2]=t*x*z+s*y;
            m.A[1,0]=t*x*y+s*z; m.A[1,1]=c+t*y*y;   m.A[1,2]=t*y*z-s*x;
            m.A[2,0]=t*x*z-s*y; m.A[2,1]=t*y*z+s*x; m.A[2,2]=c+t*z*z;
            return m;
        }
        public static Mat Around(Vec p,Vec q,double angle)
        {
            if((q-p).Length<1e-9) throw new ArgumentException("Задайте две разные точки оси.");
            return Move(p)*Rotate(q-p,angle)*Move(p*(-1));
        }
        public double Determinant()
        {
            Vec a=new Vec(A[0,0],A[0,1],A[0,2]);
            Vec b=new Vec(A[1,0],A[1,1],A[1,2]);
            Vec c=new Vec(A[2,0],A[2,1],A[2,2]);
            return a.Dot(b.Cross(c));
        }
        public static Mat LookAt(Vec eye,Vec target,Vec up)
        {
            Vec forward=(target-eye).Unit();
            Vec right=forward.Cross(up).Unit();
            Vec[] rows={ right,right.Cross(forward),forward*(-1) };
            Mat m=Identity();
            for(int i=0;i<3;i++)
            {
                m.A[i,0]=rows[i].X; m.A[i,1]=rows[i].Y; m.A[i,2]=rows[i].Z;
                m.A[i,3]=-rows[i].Dot(eye);
            }
            return m;
        }
        public static Mat Perspective(double fov,double aspect,double near,double far)
        {
            Mat m=new Mat();
            double f=1/Math.Tan(fov*Math.PI/360);
            m.A[0,0]=f/aspect; m.A[1,1]=f;
            m.A[2,2]=-(far+near)/(far-near);
            m.A[2,3]=-2*far*near/(far-near);
            m.A[3,2]=-1;
            return m;
        }
    }
}
