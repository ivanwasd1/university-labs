using System;

namespace Lab6
{
    public class Scene
    {
        public Mesh Shape;
        public Mat Model;
        public Vec[] Points,Normals;
        public Vec Center;
        public double Area,Radius;

        public Scene(Mesh shape)
        {
            Shape=shape;
            Points=new Vec[shape.Vertices.Length];
            Normals=new Vec[shape.Triangles.Count];
            Transform(Mat.Identity());
        }

        public void Transform(Mat model)
        {
            double det=model.Determinant();
            if(Math.Abs(det)<1e-10) throw new ArgumentException("Масштаб слишком мал или равен нулю.");
            foreach(double x in model.A)
                if(Math.Abs(x)>1000000) throw new ArgumentException("Слишком большое преобразование.");
            Model=model;
            Center=new Vec();
            for(int i=0;i<Points.Length;i++)
            {
                Points[i]=Model*Shape.Vertices[i];
                Center+=Points[i];
            }
            Center=Center*(1.0/Points.Length);
            Radius=0;
            foreach(Vec p in Points) Radius=Math.Max(Radius,(p-Center).Length);
            Area=0;
            for(int i=0;i<Normals.Length;i++)
            {
                Face f=Shape.Triangles[i];
                Vec n=(Points[f.B]-Points[f.A]).Cross(Points[f.C]-Points[f.A]);
                double len=n.Length;
                Area+=len/2;
                // Отражение меняет направление обхода треугольников.
                Normals[i]=len>0 ? n*((det<0 ? -1 : 1)/len) : new Vec();
            }
        }
    }
}
