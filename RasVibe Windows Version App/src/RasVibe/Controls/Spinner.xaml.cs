using System.Windows.Controls;
using System.Windows.Media;
namespace RasVibe.Controls;
public partial class Spinner : UserControl
{
    public Spinner() => InitializeComponent();
    /// <summary>Colour of the moving segment (#10b981 on Home, #38bdf8 on the splash).</summary>
    public Brush ArcBrush { get => Arc.Stroke; set => Arc.Stroke = value; }
}
