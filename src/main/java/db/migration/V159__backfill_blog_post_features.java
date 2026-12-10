package db.migration;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import com.moriba.skultem.application.services.BlogFeatureService;

/**
 * Gives the posts written before features existed (V158) the features they seem to be about, from the words in
 * their title, excerpt, tags and body (BlogFeatureService.suggest). Only posts with no features are touched, and
 * it runs once. A post nothing matched stays without features: the admin blog list's "No features" filter finds
 * those to sort by hand.
 */
public class V159__backfill_blog_post_features extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        List<Object[]> updates = new ArrayList<>();

        try (PreparedStatement select = connection.prepareStatement(
                "select id, title, excerpt, tags, content from marketing_blog_posts where features is null or features = ''");
                ResultSet rows = select.executeQuery()) {
            while (rows.next()) {
                var keys = BlogFeatureService.suggest(rows.getString("title"), rows.getString("excerpt"),
                        rows.getString("tags"), rows.getString("content"));
                if (!keys.isEmpty()) {
                    updates.add(new Object[] { String.join(",", keys), rows.getObject("id") });
                }
            }
        }

        try (PreparedStatement update = connection.prepareStatement(
                "update marketing_blog_posts set features = ? where id = ?")) {
            for (Object[] u : updates) {
                update.setString(1, (String) u[0]);
                update.setObject(2, u[1]);
                update.addBatch();
            }
            update.executeBatch();
        }
    }
}
