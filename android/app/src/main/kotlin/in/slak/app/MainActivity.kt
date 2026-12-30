package `in`.slak.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.slak.app.ui.theme.SlakColors
import `in`.slak.app.ui.theme.SlakTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SlakTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SlakColors.BgScreen,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Slak",
                            style = MaterialTheme.typography.displaySmall,
                            color = SlakColors.AccentLime,
                        )
                        Text(
                            text = "Local-first personal finance & double-entry split engine. Complete onboarding to initialize your encrypted Room ledger.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlakColors.TextMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
